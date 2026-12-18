# Security Policy

## Supported Versions

| Version | Supported          |
| ------- | ------------------ |
| 3.0.x   | :white_check_mark: |
| < 3.0   | :x: (update to the single 3.0 APK) |

Since 3.0 all official features ship inside one APK (`com.ajit.dynamicisland`) and there are no
official module APKs to keep updated. Third-party modules are separate apps maintained by their
own developers; report problems with one of those to its developer (or with the listing to this
project).

## Reporting a Vulnerability

Please report security problems **privately**, not in a public issue: open
[GitHub → Security → Report a vulnerability](https://github.com/ajitpal/dynamic-island-android/security/advisories/new)
or email the maintainer listed on [GitHub](https://github.com/ajitpal).

Include the app version, phone model and Android version, and the steps to reproduce. Please
don't attach personal data such as real notifications, recordings or calendar events.

You can expect an acknowledgement within a few days, an assessment of the report, and a fix and
advisory where warranted. Credit is given unless you prefer otherwise.

## Security model (3.0)

- **One APK, internal features.** All official features are compiled into the single APK as
  library modules. They keep their package names and run in private processes (`:ai`, `:voice`,
  `:speech`, `:screen`, `:scanner`, `:weather`, `:calendar`, `:automation`, `:updater`), so one
  can't crash or read the memory of another. Their services and activities are not exported; the
  only exported entry point is Automation Bridge's `CommandReceiver`, which requires the module's
  secret key.
- **Network.** No ads, analytics, trackers or crash reporters. The `INTERNET` permission exists
  only for features the person enables: model downloads, weather, update checks/downloads and the
  signed module catalogue (see [PRIVACY.md](PRIVACY.md)).
- **Updates.** The built-in Updater accepts an update only if its SHA-256 matches `update.json`
  and it is signed with the project's release key; Android asks the person to confirm the install.
- **Modules.** Third-party modules are separate apps. Each must be signed with a certificate on
  the allow-list (`app/src/main/res/values/modules.xml`), which grants the signature
  `MODULE_API` permission; the island pins the host certificate and checks each caller's UID.
  Modules from unverified developers only run when the person turns on Developer mode.
- **Notifications and accessibility.** The Accessibility service listens only to window-state
  events and declares `canRetrieveWindowContent=false`. Notifications are stored in the Inbox
  encrypted with an Android Keystore key.
- **Module marketplace.** The signed catalogue is verified with the release key before it is used.
