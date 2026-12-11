# iOS Installation & Update Guide (Free Personal Team)

This guide walks through installing and updating **Health is Wealth** on a physical iPhone for **`$0`** using a standard Apple ID (no `$99/yr` Apple Developer Program membership required).

---

## 1. Prerequisites (Mac)

- **Mac** with **Xcode** installed (free from the Mac App Store).
- **JDK 17** (required by the Gradle build phase that compiles the shared Kotlin Multiplatform framework):
  ```bash
  brew install openjdk@17
  ```
- **USB cable** for the initial iPhone install (subsequent updates can run over Wi-Fi).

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
3. **Sign into Xcode with your Apple ID**:
   - Open `iosApp/iosApp.xcodeproj` in Xcode.
   - Open **Xcode → Settings → Accounts → `+` → Apple ID** and sign in (this creates your free **Personal Team**).
   - Select the `iosApp` target → **Signing & Capabilities** → under **Team**, choose your **Personal Team** (or copy your Team ID into `DEVELOPMENT_TEAM` in `iosApp/Configuration/Local.xcconfig`).

---

## 3. One-Time iPhone Setup & First Install

1. Plug your iPhone into your Mac via USB and tap **Trust This Computer** if prompted.
2. Enable **Developer Mode** on the iPhone:
   - **Settings → Privacy & Security → Developer Mode → On** (the iPhone will reboot once to confirm).
3. In Xcode, select your iPhone as the run destination and click **Run (▶)** (`Cmd + R`).
   - Xcode compiles `:composeApp` via Gradle and installs `Health is Wealth` on your iPhone.
4. Trust your Personal Team certificate on the iPhone:
   - **Settings → General → VPN & Device Management → [Your Apple ID] → Trust**.
5. Launch **Health is Wealth** from your Home Screen.
6. *(Optional — enable Wi-Fi updates)* In Xcode, open **Window → Devices and Simulators**, select your iPhone, and ensure **Connect via network** is enabled so future updates don't require plugging in the cable.

---

## 4. Updating & Free Personal Team Limits

- **Installing updates**: Run `git pull` on your Mac and click **Run (▶)** in Xcode (or build/deploy from Terminal via `xcodebuild` + `xcrun devicectl`). Local app data is preserved when updating in place with the same `BUNDLE_ID` and signing team.
- **7-day certificate expiration**: Apps signed with a free Personal Team expire after **7 days** (the app will refuse to launch until re-signed, though local data stays intact). Re-running from Xcode over USB or Wi-Fi refreshes the 7-day timer.
  - *Tip*: You can automate this on your Mac with a `launchd` LaunchAgent that runs `xcodebuild` + `xcrun devicectl device install app` every few days while your Mac and iPhone share a Wi-Fi network.
- **3-app limit**: Free Personal Team accounts allow up to **3** sideloaded Xcode apps installed simultaneously on one iPhone.
- **What works on `$0` vs `$99/yr`**: Foreground Apple Health (HealthKit) reads, Garmin/Polar HTTPS APIs, and local AI coaching all work on a free Personal Team. **TestFlight** remote updates and **HealthKit Background Delivery** require a paid `$99/yr` Apple Developer Program account.
