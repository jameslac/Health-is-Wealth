# iOS Installation & Update Guide (Free Personal Team)

This guide walks through installing and updating **Health is Wealth** on a physical iPhone for **`$0`** using a standard Apple Account (no `$99/yr` Apple Developer Program membership required).

---

## 1. Prerequisites (Mac)

- **Mac** with **Xcode** installed (free from the Mac App Store).
- **JDK 17** (required by the Gradle build phase that compiles the shared Kotlin Multiplatform framework; Xcode and `deploy-ios.sh` auto-detect Homebrew `openjdk@17` or any JDK 17 registered with `/usr/libexec/java_home -v 17`):
  ```bash
  brew install openjdk@17
  ```
- **USB cable** for the initial iPhone pairing (subsequent updates run automatically over Wi-Fi in Xcode 26 / 27).

---

## 2. One-Time Mac & Xcode Setup

1. **Clone the repository**:
   ```bash
   git clone https://github.com/jameslac/Health-is-Wealth.git
   cd Health-is-Wealth
   ```
2. **Create your local signing config** (`Local.xcconfig` is gitignored so personal Bundle IDs and Team IDs are never committed):
   ```bash
   cp iosApp/Configuration/Local.xcconfig.example iosApp/Configuration/Local.xcconfig
   ```
   Open `iosApp/Configuration/Local.xcconfig` and set a unique `BUNDLE_ID` (for example, `com.<yourname>.healthiswealth`).
3. **Sign into Xcode with your Apple Account**:
   - Open `iosApp/iosApp.xcodeproj` in Xcode.
   - Open **Xcode → Settings (`Cmd + ,`) → Accounts → `+` → Apple Account** and sign in (this creates your free **Personal Team**).
   - Select the `iosApp` project in the left sidebar → `iosApp` target → **Signing & Capabilities** → under **Team**, choose your **Personal Team** (or copy your Team ID into `DEVELOPMENT_TEAM` in `iosApp/Configuration/Local.xcconfig`).

---

## 3. One-Time iPhone Setup & First Install

1. Plug your iPhone into your Mac via USB and tap **Trust This Computer** if prompted.
   - *(In Xcode 26 / 27, wireless deployment is enabled automatically once the iPhone is paired—there is no longer a "Connect via network" checkbox. You can also pair wirelessly via **Window → Devices and Simulators** → `+` → **Pair Nearby Device…**, or right-click a device → **Connect via IP Address** if Bonjour is blocked on your router.)*
2. Enable **Developer Mode** on the iPhone:
   - **Settings → Privacy & Security → Developer Mode → On** (the iPhone will reboot once to confirm).
3. In Xcode, select your iPhone in the top destination bar and click **Run (▶)** (`Cmd + R`).
   - Xcode compiles `:composeApp` via Gradle and installs `Health is Wealth` on your iPhone.
4. Trust your Personal Team certificate on the iPhone:
   - **Settings → General → VPN & Device Management → [Your Apple Account] → Trust**.
5. Launch **Health is Wealth** from your Home Screen.

---

## 4. How Updates & the 7-Day Free Limit Work

- **7-day certificate expiration**: Apps signed with a free Personal Team expire after **7 days**. On day 8 the app refuses to open until re-signed (**local health data is preserved** as long as you re-install in place without deleting the app; once Milestone 2 lands, export regular encrypted local backups as well). Re-installing over the existing app with the same `BUNDLE_ID` and Personal Team resets the 7-day timer and applies any new code updates at the same time.
- **Manual Wi-Fi update**: On the same Wi-Fi network as your iPhone, run `git pull` and click **Run (▶)** in Xcode (no cable needed), or run `./iosApp/scripts/deploy-ios.sh`.
- **Free Personal Team limits**: Up to **3** sideloaded Xcode apps installed simultaneously per iPhone, up to **3** registered personal devices, and up to **10** App IDs per rolling 7-day window.
- **What works on `$0` vs `$99/yr`**: Foreground Apple Health (HealthKit) reads, local notifications, Garmin/Polar/Challenge Hub HTTPS APIs, and BYOK AI coaching all work on a free Personal Team. **TestFlight** remote updates (90-day builds, no Mac required every 7 days), **APNs remote push notifications**, and **HealthKit Background Delivery** require a paid `$99/yr` Apple Developer Program account.

---

## 5. Optional: Automatic Wi-Fi Refresh & Updates (`launchd`)

You can use [`iosApp/scripts/deploy-ios.sh`](../iosApp/scripts/deploy-ios.sh) to pull updates and refresh the 7-day signature automatically over home Wi-Fi:

1. **Find your iPhone's name or CoreDevice identifier**:
   ```bash
   ./iosApp/scripts/deploy-ios.sh --list
   ```
2. **Test a wireless update manually**:
   ```bash
   ./iosApp/scripts/deploy-ios.sh --device "<YOUR_IPHONE_NAME_OR_ID>" --pull
   ```
3. **Optional daily background schedule (`launchd`)**:
   Save a plist at `~/Library/LaunchAgents/com.healthiswealth.ios-refresh.plist` (replacing `/PATH/TO/Health-is-Wealth` and `<YOUR_IPHONE_NAME_OR_ID>`):
   ```xml
   <?xml version="1.0" encoding="UTF-8"?>
   <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
   <plist version="1.0">
   <dict>
     <key>Label</key>
     <string>com.healthiswealth.ios-refresh</string>
     <key>ProgramArguments</key>
     <array>
       <string>/PATH/TO/Health-is-Wealth/iosApp/scripts/deploy-ios.sh</string>
       <string>--device</string>
       <string>&lt;YOUR_IPHONE_NAME_OR_ID&gt;</string>
       <string>--pull</string>
       <string>--skip-if-offline</string>
     </array>
     <key>StartCalendarInterval</key>
     <dict>
       <key>Hour</key>
       <integer>20</integer>
       <key>Minute</key>
       <integer>0</integer>
     </dict>
     <key>StandardOutPath</key>
     <string>/tmp/healthiswealth-ios-refresh.log</string>
     <key>StandardErrorPath</key>
     <string>/tmp/healthiswealth-ios-refresh.log</string>
   </dict>
   </plist>
   ```
   Load it with:
   ```bash
   launchctl bootstrap "gui/$(id -u)" ~/Library/LaunchAgents/com.healthiswealth.ios-refresh.plist
   ```
   *(To stop it later: `launchctl bootout "gui/$(id -u)" ~/Library/LaunchAgents/com.healthiswealth.ios-refresh.plist`.)*

   **Caveats**: Your Mac must be awake and on the same Wi-Fi network as your iPhone at least once every 7 days; after an iPhone reboot you must unlock the phone once before `devicectl` can reach it wirelessly; and every few weeks Xcode's Apple Account session may expire (`session has expired` in `/tmp/healthiswealth-ios-refresh.log`), requiring a quick 2FA sign-in refresh under **Xcode → Settings → Accounts**.
