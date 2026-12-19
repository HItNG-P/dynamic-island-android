# Keep services referenced from the manifest (R8 keeps these automatically; listed for clarity)
-keep class com.ajit.dynamicisland.service.** { *; }

# Built-in module entry points (activities/services are kept by the manifest anyway; these cover
# classes instantiated by name or from native/AIDL callbacks).
-keep class com.ajit.dynamicisland.module.** { *; }

# LiteRT-LM calls into Kotlin classes from JNI and uses Gson reflection.
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.gson.** { *; }
-dontwarn com.google.errorprone.annotations.**

# ONNX Runtime's Java API (Speech Pack) is called from native code.
-keep class ai.onnxruntime.** { *; }

# Moonshine (Meeting Notes) uses JNI callbacks into these classes.
-keep class ai.moonshine.voice.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# ML Kit GenAI (Gemini Nano) and AICore callbacks.
-keep class com.google.mlkit.genai.** { *; }
-dontwarn com.google.mlkit.genai.**
