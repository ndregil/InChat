# InChat
is a full featured XMPP Client for Android.
# Screenshots
![Navigation Drawer](screenshots/navigation_drawer.jpg)

![Chat Rooms](screenshots/rooms.jpg)

![Private message](screenshots/private_message.jpg)

![groupchat](screenshots/groupchat.jpg)

![InChat Feed](screenshots/feed_explorer.jpg)

![Comments and like](screenshots/comment_like.jpg)

![InChat Settings](screenshots/settings.jpg)

An XMPP chat app for Android (Kotlin, Jetpack Compose, Room, Firebase).

This README explains how to build the APK from source. Bahasa Indonesia: see [README.md](README.md).

## Modules

| Module | Purpose |
| --- | --- |
| `app` | Main application and primary screens |
| `core` | Shared models and code |
| `feature-chat` | Chat and calling features |
| `feature-feed-settings` | Feed and Settings features |
| `i18n` | Multi-language strings |
| `ui-components` | Shared UI components |
| `xmpp-data` | XMPP connection, repository, and ViewModel |

## Requirements

- JDK 21
- Android SDK: latest platform and build-tools (Gradle downloads anything missing)
- Internet connection for the first build (dependency download)
- About 5 GB of free storage and at least 4 GB of RAM

## Files that are not in the repo

These three files are device-specific and are not stored in Git. Create or copy them into the project folder before building.

| File | Location | How to get it |
| --- | --- | --- |
| `local.properties` | Project root | Add `sdk.dir=/path/to/android-sdk` |
| `google-services.json` | `app/` folder | Download from the Firebase Console (Project settings, Your apps) |
| `debug.keystore` | Project root | See the `keytool` command below |

Create `debug.keystore`:

```
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Never commit these three files to GitHub.

## Build on a computer (Android Studio)

1. Open the project folder in Android Studio and wait for the Gradle sync to finish.
2. Put `google-services.json` in `app/` and `debug.keystore` in the project root.
3. Choose Build, Build APK(s), or run this in a terminal:

```
./gradlew assembleDebug
```

## Build on Termux (Android)

### 1. Install the tools (one time)

Use Termux from F-Droid or GitHub, not the Play Store.

```
pkg update && pkg upgrade -y
pkg install openjdk-21 gradle aapt aapt2 apksigner git wget unzip zip -y
```

### 2. Install the Android SDK

The `android-sdk` package is not available in the Termux repo, so use Google's official command-line tools:

```
mkdir -p $HOME/android-sdk/cmdline-tools
cd $HOME/android-sdk/cmdline-tools
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip commandlinetools-linux-*.zip
mv cmdline-tools latest
```

If `wget` fails because the version number has changed, get the latest link from developer.android.com/studio.

### 3. Set environment variables

```
cat > ~/.bashrc << 'EOF'
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(command -v java))))
export ANDROID_HOME=$HOME/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin
EOF
source ~/.bashrc
```

Install the SDK components:

```
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
```

### 4. Termux-specific Gradle settings

The `aapt2` bundled with the SDK is built for x86 and does not run on a phone. Point Gradle to Termux's own `aapt2` through the global file (not a file inside the project):

```
mkdir -p ~/.gradle
printf '%s\n' 'android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2' 'org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8' > ~/.gradle/gradle.properties
aapt2 version
```

### 5. Get the project and prepare the files

```
git clone https://github.com/ndregil/InChat.git ~/InChat
cd ~/InChat
echo "sdk.dir=$HOME/android-sdk" > local.properties
chmod +x gradlew
```

Copy `google-services.json` into `app/` and `debug.keystore` into the project root (see "Files that are not in the repo").

### 6. Build

```
./gradlew assembleDebug
```

The first build can take 10 to 30 minutes. Do not close Termux and keep the screen on while it runs. Later builds are much faster.

### 7. Get the APK

The result is at `app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone's storage:

```
termux-setup-storage
cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/
```

## Release build

A release build uses its own keystore (not `debug.keystore`). The configuration in `app/build.gradle.kts` reads the variables below, and the key alias is `upload`:

```
export KEYSTORE_PATH=$HOME/inchat-release.jks
export STORE_PASSWORD='keystore-password'
export KEY_PASSWORD='key-password'
./gradlew assembleRelease
```

The result is at `app/build/outputs/apk/release/app-release.apk`.

Keep the release keystore outside the project folder and make a backup. If you lose it, new APKs cannot update the app that is already installed. Never write passwords in files that go into Git.

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| `Keystore file debug.keystore not found` | Copy or create `debug.keystore` in the project root |
| `Unresolved reference default_web_client_id` | Copy `google-services.json` into `app/` |
| `Syntax error: ")" unexpected` from AAPT2 (Termux) | Fill in `~/.gradle/gradle.properties` (step 4), then run `./gradlew --stop` |
| `CANNOT LINK EXECUTABLE aapt2` (Termux) | Run `pkg upgrade -y`, then `pkg reinstall aapt2 -y` |
| `Daemon disappeared` or out of memory | Adjust `-Xmx` in `~/.gradle/gradle.properties` and close other apps |
| `./gradlew` finishes instantly with no output | Run `rm gradlew gradlew.bat`, then `gradle wrapper` |

## License

See the `LICENSE` file.
