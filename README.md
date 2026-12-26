# InChat
is a full featured XMPP Client for Android.
# Screenshots
![Navigation Drawer](screenshots/navigation_drawer.jpg)

<<<<<<< HEAD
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

=======
Aplikasi chat XMPP untuk Android (Kotlin, Jetpack Compose, Room, Firebase).

README ini menjelaskan cara membangun (build) APK dari kode sumber.

## Struktur modul

| Modul | Fungsi |
| --- | --- |
| `app` | Aplikasi utama dan layar-layar utama |
| `core` | Model dan kode bersama |
| `feature-chat` | Fitur chat dan panggilan |
| `feature-feed-settings` | Fitur Feed dan Pengaturan |
| `i18n` | Teks multi bahasa |
| `ui-components` | Komponen UI bersama |
| `xmpp-data` | Koneksi XMPP, repository, dan ViewModel |

## Kebutuhan

- JDK 21
- Android SDK: platform dan build-tools versi terbaru (Gradle mengunduh yang kurang)
- Koneksi internet untuk build pertama (unduh dependensi)
- Ruang penyimpanan sekitar 5 GB dan RAM minimal 4 GB

## File yang tidak ada di repo

Tiga file ini khusus perangkat dan tidak disimpan di Git. Buat atau salin sendiri di folder proyek sebelum build.

| File | Letak | Cara mendapatkan |
| --- | --- | --- |
| `local.properties` | Folder utama | Isi `sdk.dir=/path/ke/android-sdk` |
| `google-services.json` | Folder `app/` | Unduh dari Firebase Console (Project settings, Your apps) |
| `debug.keystore` | Folder utama | Lihat perintah `keytool` di bawah |

Buat `debug.keystore`:

>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5
```
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

<<<<<<< HEAD
Never commit these three files to GitHub.

## Build on a computer (Android Studio)

1. Open the project folder in Android Studio and wait for the Gradle sync to finish.
2. Put `google-services.json` in `app/` and `debug.keystore` in the project root.
3. Choose Build, Build APK(s), or run this in a terminal:
=======
Jangan commit ketiga file ini ke GitHub.

## Build di komputer (Android Studio)

1. Buka folder proyek di Android Studio dan tunggu sinkronisasi Gradle selesai.
2. Letakkan `google-services.json` di `app/` dan `debug.keystore` di folder utama.
3. Pilih Build, Build APK(s), atau jalankan lewat terminal:
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
./gradlew assembleDebug
```

<<<<<<< HEAD
## Build on Termux (Android)

### 1. Install the tools (one time)

Use Termux from F-Droid or GitHub, not the Play Store.
=======
## Build di Termux (Android)

### 1. Pasang alat (sekali saja)

Gunakan Termux dari F-Droid atau GitHub, bukan Play Store.
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
pkg update && pkg upgrade -y
pkg install openjdk-21 gradle aapt aapt2 apksigner git wget unzip zip -y
```

<<<<<<< HEAD
### 2. Install the Android SDK

The `android-sdk` package is not available in the Termux repo, so use Google's official command-line tools:
=======
### 2. Pasang Android SDK

Paket `android-sdk` tidak tersedia di repo Termux, jadi pakai command-line tools resmi Google:
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
mkdir -p $HOME/android-sdk/cmdline-tools
cd $HOME/android-sdk/cmdline-tools
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip commandlinetools-linux-*.zip
mv cmdline-tools latest
```

<<<<<<< HEAD
If `wget` fails because the version number has changed, get the latest link from developer.android.com/studio.

### 3. Set environment variables
=======
Kalau `wget` gagal karena nomor versi berubah, ambil link terbaru di developer.android.com/studio.

### 3. Atur variabel lingkungan
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
cat > ~/.bashrc << 'EOF'
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(command -v java))))
export ANDROID_HOME=$HOME/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin
EOF
source ~/.bashrc
```

<<<<<<< HEAD
Install the SDK components:
=======
Pasang komponen SDK:
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
```

<<<<<<< HEAD
### 4. Termux-specific Gradle settings

The `aapt2` bundled with the SDK is built for x86 and does not run on a phone. Point Gradle to Termux's own `aapt2` through the global file (not a file inside the project):
=======
### 4. Pengaturan Gradle khusus Termux

`aapt2` bawaan SDK berarsitektur x86 dan tidak jalan di HP. Arahkan Gradle ke `aapt2` milik Termux lewat file global (bukan file di dalam proyek):
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
mkdir -p ~/.gradle
printf '%s\n' 'android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2' 'org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8' > ~/.gradle/gradle.properties
aapt2 version
```

<<<<<<< HEAD
### 5. Get the project and prepare the files
=======
### 5. Ambil proyek dan siapkan file
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
git clone https://github.com/ndregil/InChat.git ~/InChat
cd ~/InChat
echo "sdk.dir=$HOME/android-sdk" > local.properties
chmod +x gradlew
```

<<<<<<< HEAD
Copy `google-services.json` into `app/` and `debug.keystore` into the project root (see "Files that are not in the repo").
=======
Salin `google-services.json` ke `app/` dan `debug.keystore` ke folder utama (lihat bagian "File yang tidak ada di repo").
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

### 6. Build

```
./gradlew assembleDebug
```

<<<<<<< HEAD
The first build can take 10 to 30 minutes. Do not close Termux and keep the screen on while it runs. Later builds are much faster.

### 7. Get the APK

The result is at `app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone's storage:
=======
Build pertama bisa 10 sampai 30 menit. Jangan tutup Termux dan biarkan layar menyala selama build. Build berikutnya jauh lebih cepat.

### 7. Ambil APK

Hasilnya ada di `app/build/outputs/apk/debug/app-debug.apk`. Salin ke penyimpanan HP:
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

```
termux-setup-storage
cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/
```

<<<<<<< HEAD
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
=======
## Build release

Release memakai keystore sendiri (bukan `debug.keystore`). Konfigurasi di `app/build.gradle.kts` membaca variabel berikut, dan alias kuncinya adalah `upload`:

```
export KEYSTORE_PATH=$HOME/inchat-release.jks
export STORE_PASSWORD='password-keystore'
export KEY_PASSWORD='password-kunci'
./gradlew assembleRelease
```

Hasilnya di `app/build/outputs/apk/release/app-release.apk`.

Simpan keystore release di luar folder proyek dan buat cadangannya. Kalau hilang, APK baru tidak bisa memperbarui aplikasi yang sudah terpasang. Jangan menulis password di file yang masuk ke Git.

## Masalah umum
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5

| Gejala | Solusi |
| --- | --- |
| `Keystore file debug.keystore not found` | Salin atau buat `debug.keystore` di folder utama |
| `Unresolved reference default_web_client_id` | Salin `google-services.json` ke `app/` |
| `Syntax error: ")" unexpected` dari AAPT2 (Termux) | Isi `~/.gradle/gradle.properties` (langkah 4), lalu `./gradlew --stop` |
| `CANNOT LINK EXECUTABLE aapt2` (Termux) | `pkg upgrade -y` lalu `pkg reinstall aapt2 -y` |
| `Daemon disappeared` atau kehabisan memori | Sesuaikan `-Xmx` di `~/.gradle/gradle.properties`, tutup aplikasi lain |
| `./gradlew` langsung selesai tanpa pesan | `rm gradlew gradlew.bat`, lalu `gradle wrapper` |

<<<<<<< HEAD
See the `LICENSE` file.
=======
## Lisensi

Lihat file `LICENSE`.
>>>>>>> 31250c5d9b89015104cc8788229173bdda477de5
