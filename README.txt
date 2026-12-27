Drive Dashboard 0.1   local.drive.dashboard
Native Java Android 9, no Gradle dependencies. Build from this folder in Bash on macOS/Linux with JDK 17, SDK platform android-28, Build Tools 35.0.1 and zip.
Set JAVA_HOME and ANDROID_HOME to those installations. Export KEYSTORE as an absolute path to your own signing keystore, and STOREPASS as its password. Use a single key with the same password. Run bash build.sh. It outputs Dashboard.apk.
The private key is deliberately excluded from this archive. An independently signed build cannot be installed over this test APK without uninstalling first. Preserve your key for your own future updates.
See Install-and-test.txt for permissions, limitations and weather credits.
