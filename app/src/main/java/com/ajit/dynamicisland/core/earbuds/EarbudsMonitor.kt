package com.ajit.dynamicisland.core.earbuds

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.ajit.dynamicisland.R
import com.ajit.dynamicisland.core.Colors
import com.ajit.dynamicisland.core.IslandActivity
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.Kind
import com.ajit.dynamicisland.core.Prefs
import java.util.UUID

/**
 * Earbuds support (F2/F6): AirPods, Xiaomi/Redmi/POCO Buds and any Bluetooth audio device.
 *
 *  - Shows the connected earbuds with the battery the device exposes: the hidden
 *    [BluetoothDevice.getBatteryLevel] API (what Android uses for many earbuds), the standard
 *    Bluetooth GATT Battery Service (0x180F / 0x2A19) for LE/dual devices, and for AirPods the
 *    left/right/case levels in Apple's BLE proximity-pairing advertisement ([AirPodsBle], community
 *    reverse-engineered; only while the AirPods broadcast it). If no source reports a level the card
 *    still shows the name and "Connected" (never a guessed number).
 *  - Detects when a call is running through the earbuds (AudioManager mode + communication device)
 *    and shows a live "On call · <earbuds>" card until the call ends.
 *
 * All Bluetooth calls are guarded: without BLUETOOTH_CONNECT / BLUETOOTH_SCAN the monitor simply
 * stays quiet (no crash, no fake data).
 */
// Bluetooth calls are wrapped in try/catch (SecurityException) and the scan checks BLUETOOTH_SCAN
// explicitly; the GATT path checks BLUETOOTH_CONNECT. MissingPermission is suppressed here because
// lint cannot see those guards across the reflection/helper methods.
@SuppressLint("MissingPermission")
class EarbudsMonitor(private val ctx: Context, private val prefs: Prefs) {
    companion object {
        private const val TAG = "Earbuds"
        private const val CARD = "sys:earbuds"
        private const val CALL_CARD = "sys:earbuds-call"
        private val BAS_SERVICE: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        private val BAS_LEVEL: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        private val BT_AUDIO_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
        )
    }

    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val adapter: BluetoothAdapter? = try { ctx.getSystemService(BluetoothManager::class.java)?.adapter } catch (_: Exception) { null }

    private var device: BluetoothDevice? = null
    private var name: String? = null
    private var battery: Int? = null
    /** AirPods left/right/case levels from Apple's BLE advertisement, when the model broadcasts them. */
    private var airpods: AirPodsBle.Info? = null
    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var scanStopper: Runnable? = null
    private var callStart = 0L
    private var inCall = false
    private var gatt: BluetoothGatt? = null
    private var gattTried = false
    private var polling = false
    private var started = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    @Suppress("DEPRECATION")
                    val d = try { i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) } catch (_: Exception) { null }
                    if (d != null && looksLikeAudio(d)) connectTo(d)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    @Suppress("DEPRECATION")
                    val d = try { i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) } catch (_: Exception) { null }
                    if (d != null && sameDevice(d)) dropped()
                }
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                    val level = i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (level in 0..100 && device != null) { battery = level; publishBattery() }
                }
            }
        }
    }

    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<AudioDeviceInfo>?) = refresh()
        override fun onAudioDevicesRemoved(removed: Array<AudioDeviceInfo>?) = refresh()
    }

    private val poll = object : Runnable {
        override fun run() {
            checkCall()
            if (polling) main.postDelayed(this, 1500)
        }
    }

    fun start() {
        if (started) return
        started = true
        try {
            ContextCompat.registerReceiver(ctx, receiver, IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
        try { audio?.registerAudioDeviceCallback(audioCallback, main) } catch (_: Exception) {}
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        polling = false
        main.removeCallbacks(poll)
        try { ctx.unregisterReceiver(receiver) } catch (_: Exception) {}
        try { audio?.unregisterAudioDeviceCallback(audioCallback) } catch (_: Exception) {}
        stopBleScan()
        closeGatt()
        removeCards()
        device = null; name = null; battery = null; airpods = null; inCall = false
    }

    /** Called when settings change (e.g. the earbuds switch is turned on). */
    fun refresh() {
        if (!started) return
        if (!prefs.earbuds) { removeCards(); polling = false; main.removeCallbacks(poll); stopBleScan(); return }
        if (device == null) {
            val bt = findAudioDevice()
            if (bt == null) {
                // Audio device may be known through AudioManager even without an ACL broadcast.
                val a = audioDevice()
                if (a != null) { name = a.productName?.toString()?.takeIf { it.isNotBlank() }; }
                return
            }
            connectTo(bt)
            return
        }
        // Still connected?
        val still = try {
            val connected = audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.any { it.type in BT_AUDIO_TYPES } == true
            connected || adapter?.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED
        } catch (_: Exception) { false }
        if (!still) dropped() else {
            if (isAirPods(name) && airpods == null) startBleScan()
            publishBattery()
        }
    }

    // ------------------------------------------------------------------ discovery

    private fun audioDevice(): AudioDeviceInfo? = try {
        audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull { it.type in BT_AUDIO_TYPES }
    } catch (_: Exception) { null }

    private fun findAudioDevice(): BluetoothDevice? {
        val a = audioDevice() ?: return null
        val wanted = a.productName?.toString()?.trim().orEmpty()
        return try {
            adapter?.bondedDevices?.firstOrNull { d ->
                val n = try { d.name } catch (_: Exception) { null } ?: ""
                (wanted.isNotBlank() && n.equals(wanted, ignoreCase = true)) || looksLikeAudio(d)
            }?.takeIf { d ->
                // Only if it is actually connected (A2DP or HEADSET).
                try {
                    adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED ||
                        adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothAdapter.STATE_CONNECTED
                } catch (_: Exception) { false }
            }
        } catch (_: Exception) { null }
    }

    private fun looksLikeAudio(d: BluetoothDevice): Boolean {
        val n = try { d.name } catch (_: Exception) { null }?.lowercase().orEmpty()
        if (n.contains("airpods") || n.contains("beats") || n.contains("buds") || n.contains("earbud") || n.contains("earphone") ||
            n.contains("redmi") || n.contains("xiaomi") || n.contains("poco") || n.contains("realme") || n.contains("oneplus") ||
            n.contains("jabra") || n.contains("bose") || n.contains("sennheiser") || n.contains("boat") || n.contains("noise")) return true
        return try {
            val cls = d.bluetoothClass
            cls?.majorDeviceClass == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO
        } catch (_: Exception) { false }
    }

    private fun connectTo(d: BluetoothDevice) {
        if (device != null && sameDevice(d)) return
        closeGatt()
        device = d
        gattTried = false
        inCall = false
        battery = null
        airpods = null
        name = try { d.name } catch (_: Exception) { null } ?: audioDevice()?.productName?.toString() ?: "Earbuds"
        if (!prefs.earbuds) return
        val hidden = hiddenBattery(d)
        if (hidden != null) {
            battery = hidden
            publishBattery()
        } else {
            publishBattery() // shows "Connected" first; battery follows if GATT or the AirPods broadcast report it
            readGattBattery(d)
        }
        if (isAirPods(name)) startBleScan()
        polling = true
        main.removeCallbacks(poll)
        main.post(poll)
    }

    private fun dropped() {
        stopBleScan()
        closeGatt()
        device = null; name = null; battery = null; airpods = null; inCall = false
        polling = false
        main.removeCallbacks(poll)
        runCatching { IslandRepository.remove(CARD) }
        runCatching { IslandRepository.remove(CALL_CARD) }
    }

    // ------------------------------------------------------------------ AirPods BLE battery

    private fun isAirPods(n: String?): Boolean = n?.contains("airpods", ignoreCase = true) == true

    /**
     * AirPods broadcast left/right/case battery in Apple's BLE proximity-pairing advertisement.
     * Scan briefly while connected; stop as soon as a level is read (or after 20 s) to save battery.
     */
    private fun startBleScan() {
        if (!prefs.earbuds || scanner != null) return
        if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.BLUETOOTH_SCAN) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        try {
            val sc = adapter?.bluetoothLeScanner ?: return
            val filter = ScanFilter.Builder()
                .setManufacturerData(AirPodsBle.APPLE_MANUFACTURER_ID, byteArrayOf(0x07, 0x19))
                .build()
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult?) { handleScan(result) }
                override fun onBatchScanResults(results: MutableList<ScanResult>?) { results?.forEach { handleScan(it) } }
                override fun onScanFailed(errorCode: Int) { stopBleScan() }
            }
            sc.startScan(listOf(filter), settings, cb)
            scanner = sc
            scanCallback = cb
            val stop = Runnable { stopBleScan() }
            scanStopper = stop
            main.postDelayed(stop, 20_000)
        } catch (_: Exception) {
            stopBleScan()
        }
    }

    private fun handleScan(result: ScanResult?) {
        if (result == null || !prefs.earbuds || !isAirPods(name)) return
        val data = try { result.scanRecord?.getManufacturerSpecificData(AirPodsBle.APPLE_MANUFACTURER_ID) } catch (_: Exception) { null }
        val info = AirPodsBle.parse(data) ?: return
        if (!info.anyBattery) return
        val changed = info != airpods
        airpods = info
        if (changed) {
            // Use the model name when the generic device name only says "AirPods".
            if (name?.equals("AirPods", ignoreCase = true) == true) name = info.model
            publishBattery()
            stopBleScan() // got what we needed; no need to keep scanning
        }
    }

    private fun stopBleScan() {
        scanStopper?.let { main.removeCallbacks(it) }
        scanStopper = null
        val sc = scanner
        val cb = scanCallback
        scanner = null
        scanCallback = null
        if (sc != null && cb != null) try { sc.stopScan(cb) } catch (_: Exception) {}
    }

    /** Same Bluetooth device, without touching addresses when BLUETOOTH_CONNECT isn't granted. */
    private fun sameDevice(d: BluetoothDevice): Boolean {
        return try {
            val cur = device ?: return false
            cur.address == d.address
        } catch (_: Exception) { false }
    }

    // ------------------------------------------------------------------ battery

    /** Hidden API used by Android's own Bluetooth settings on many phones; null if unavailable. */
    private fun hiddenBattery(d: BluetoothDevice): Int? = try {
        (d.javaClass.getMethod("getBatteryLevel").invoke(d) as? Int)?.takeIf { it in 0..100 }
    } catch (_: Exception) { null }

    /** Standard Bluetooth GATT Battery Service (0x180F / 0x2A19). Best effort, one attempt per connection. */
    private fun readGattBattery(d: BluetoothDevice) {
        if (gattTried) return
        gattTried = true
        if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        try {
            gatt = d.connectGatt(ctx, false, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        try { g.discoverServices() } catch (_: Exception) { closeGatt() }
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) closeGatt()
                }

                override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                    try {
                        val ch = g.getService(BAS_SERVICE)?.getCharacteristic(BAS_LEVEL)
                        if (ch == null) { closeGatt(); return }
                        if (!g.readCharacteristic(ch)) closeGatt()
                    } catch (_: Exception) { closeGatt() }
                }

                override fun onCharacteristicRead(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
                    onLevel(value, status)
                }

                @Deprecated("Deprecated in Java")
                override fun onCharacteristicRead(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                    @Suppress("DEPRECATION")
                    onLevel(characteristic.value, status)
                }

                private fun onLevel(value: ByteArray?, status: Int) {
                    val level = if (status == BluetoothGatt.GATT_SUCCESS && value != null && value.isNotEmpty()) value[0].toInt() and 0xFF else -1
                    if (level in 0..100) main.post {
                        if (device != null && prefs.earbuds) { battery = level; publishBattery() }
                    }
                    closeGatt()
                }
            }, BluetoothDevice.TRANSPORT_LE)
            main.postDelayed({ closeGatt() }, 8000)
        } catch (e: Exception) {
            Log.w(TAG, "GATT battery unavailable", e)
            gatt = null
        }
    }

    private fun closeGatt() {
        gatt?.let { g -> try { g.disconnect() } catch (_: Exception) {}; try { g.close() } catch (_: Exception) {} }
        gatt = null
    }

    // ------------------------------------------------------------------ cards

    private fun publishBattery() {
        if (!prefs.earbuds) return
        val n = name ?: return
        val brand = brandLabel(n)
        val ap = airpods?.takeIf { it.anyBattery }
        val text = when {
            ap != null -> "Connected · ${ap.summary()}"
            battery != null -> "Connected · battery $battery%"
            else -> "Connected"
        }
        val compact = if (ap != null) ap.compact() else battery?.let { "$it%" } ?: brand
        val level = ap?.let { listOfNotNull(it.left, it.right, it.case).minOrNull() } ?: battery
        runCatching {
            IslandRepository.upsert(IslandActivity(
                id = CARD, kind = Kind.SYSTEM, packageName = ctx.packageName,
                title = n, text = text, icon = ContextCompat.getDrawable(ctx, R.drawable.ic_headphones), tintIcon = true,
                accent = if ((level ?: 100) <= 20) Colors.RED else Colors.GREEN, compactText = compact,
                progress = if (ap != null) {
                    val lv = listOfNotNull(ap.left, ap.right, ap.case)
                    if (lv.isEmpty()) -1f else (lv.average() / 100.0).toFloat()
                } else battery?.let { it / 100f } ?: -1f,
                expiresAt = System.currentTimeMillis() + 4500, contentHash = (n + ":" + text).hashCode(),
            ))
        }
    }

    private fun brandLabel(n: String): String = when {
        n.contains("airpods", true) -> "AirPods"
        n.contains("redmi", true) || n.contains("xiaomi", true) || n.contains("poco", true) -> "Xiaomi"
        else -> "Earbuds"
    }

    // ------------------------------------------------------------------ in-call

    private fun checkCall() {
        if (!prefs.earbuds || device == null) {
            if (inCall) endCall()
            return
        }
        val mode = try { audio?.mode ?: AudioManager.MODE_NORMAL } catch (_: Exception) { AudioManager.MODE_NORMAL }
        val inVoice = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
        val viaBt = try {
            val dev = if (Build.VERSION.SDK_INT >= 31) audio?.communicationDevice else null
            if (dev != null) dev.type in setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
            else audio?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO } == true
        } catch (_: Exception) { false }
        if (inVoice && viaBt) {
            if (!inCall) {
                inCall = true
                callStart = System.currentTimeMillis()
                val n = name ?: "Earbuds"
                runCatching {
                    IslandRepository.upsert(IslandActivity(
                        id = CALL_CARD, kind = Kind.SYSTEM, packageName = ctx.packageName,
                        title = "On call · $n", text = "Call audio through your earbuds",
                        icon = ContextCompat.getDrawable(ctx, R.drawable.ic_phone), tintIcon = true,
                        accent = Colors.GREEN, compactText = "Call", chronoBase = callStart,
                        contentHash = callStart.hashCode(),
                    ))
                }
            }
        } else if (inCall) endCall()
    }

    private fun endCall() {
        inCall = false
        runCatching { IslandRepository.remove(CALL_CARD) }
    }

    private fun removeCards() {
        runCatching { IslandRepository.remove(CARD) }
        runCatching { IslandRepository.remove(CALL_CARD) }
    }
}
