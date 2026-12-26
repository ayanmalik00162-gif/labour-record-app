# Installation & Build Guide — Labour Record (لیبر ریکارڈ)

**Official Branding:** Labour Record / لیبر ریکارڈ  
**Developer Credit:** Developed by Madni • 03465440313  
**Package ID:** `com.madni.labourrecord` (Debug: `com.madni.labourrecord.debug`)  
**Min Android:** Android 8.0 (API 26) | **Target Android:** Android 15 (API 35) | **Compile SDK:** 35

---

## 1. Installing the APK on an Android Phone

### Option A: Debug APK (for testing)
1. Copy `LabourRecord-debug.apk` to your Android phone.
2. Open **File Manager** and tap `LabourRecord-debug.apk`.
3. If prompted, allow **Install from unknown sources** for your file manager.
4. Tap **Install**, then **Open**.
5. Turn off Wi-Fi and Mobile Data — all features work 100% offline!

### Option B: Release APK (production build, shrunk & optimized)
1. Copy `LabourRecord-release.apk` to your Android phone.
2. Tap to install (if the debug version was installed, both can coexist because debug uses `.debug` suffix).

---

## 2. Opening & Building in Android Studio

1. Open Android Studio (Ladybug / 2024.2 or newer recommended).
2. Select **File → Open** and choose the `LabourRecord/` directory.
3. Ensure **JDK 17 or JDK 21** is configured under **Settings → Build Tools → Gradle**.
4. Wait for Gradle Sync to finish.
5. Build from command line:
   ```bash
   ./gradlew testDebugUnitTest          # Run unit tests
   ./gradlew assembleDebug              # Build Debug APK
   ./gradlew assembleRelease            # Build Signed Release APK
   ./gradlew bundleRelease              # Build Signed AAB for Google Play
   ```

---

## 3. Google Play Store Release Signing (AAB)

> **Important Security Notice:** A local build keystore was generated inside `keystore/labour-record-release.jks` so the release APK and AAB compile and sign cleanly for testing. Before publishing publicly to Google Play Console, generate your own private upload keystore and store it safely offline:

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias labourrecord
```

Update `keystore.properties` (excluded from Git via `.gitignore`):
```properties
storeFile=keystore/my-upload-key.jks
storePassword=YOUR_SECURE_PASSWORD
keyAlias=labourrecord
keyPassword=YOUR_SECURE_PASSWORD
```

Then run `./gradlew bundleRelease` and upload `app/build/outputs/bundle/release/app-release.aab` to Google Play Console.

### Play Store Compliance Checklist
- ✅ Zero ads in initial version
- ✅ Zero unnecessary permissions (`INTERNET`, `CAMERA`, `LOCATION`, `CONTACTS`, `READ_PHONE_STATE` are NOT requested)
- ✅ Uses `FileProvider` and `MediaStore` / SAF (Scoped Storage compliant)
- ✅ 64-bit / universal ABI compatible (pure Kotlin/Compose/Room)
- ✅ Adaptive launcher icon (`mipmap-anydpi-v26`)
- ✅ Full Urdu & English resources (`enableSplit = false` in AAB bundle)
- ✅ Target SDK 35 (Android 15)
