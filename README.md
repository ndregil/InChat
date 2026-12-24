# InChat
is a full featured XMPP Client for Android.
# Secreenshots
![Navigation Drawer](screenshots/navigation_drawer.jpg)

![Chat Rooms](screenshots/rooms.jpg)

![Private message](screenshots/private_message.jpg)

![groupchat](screenshots/groupchat.jpg)

![InChat Feed](screenshots/feed_explorer.jpg)

![Comments and like](screenshots/comment_like.jpg)

![InChat Settings](screenshots/settings.jpg)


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

```
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Jangan commit ketiga file ini ke GitHub.

## Build di komputer (Android Studio)

1. Buka folder proyek di Android Studio dan tunggu sinkronisasi Gradle selesai.
2. Letakkan `google-services.json` di `app/` dan `debug.keystore` di folder utama.
3. Pilih Build, Build APK(s), atau jalankan lewat terminal:

```
./gradlew assembleDebug
```

## Build di Termux (Android)

### 1. Pasang alat (sekali saja)

Gunakan Termux dari F-Droid atau GitHub, bukan Play Store.

```
pkg update && pkg upgrade -y
pkg install openjdk-21 gradle aapt aapt2 apksigner git wget unzip zip -y
```

### 2. Pasang Android SDK

Paket `android-sdk` tidak tersedia di repo Termux, jadi pakai command-line tools resmi Google:

```
mkdir -p $HOME/android-sdk/cmdline-tools
cd $HOME/android-sdk/cmdline-tools
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip commandlinetools-linux-*.zip
mv cmdline-tools latest
```

Kalau `wget` gagal karena nomor versi berubah, ambil link terbaru di developer.android.com/studio.

### 3. Atur variabel lingkungan

```
cat > ~/.bashrc << 'EOF'
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(command -v java))))
export ANDROID_HOME=$HOME/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin
EOF
source ~/.bashrc
```

Pasang komponen SDK:

```
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"
```

### 4. Pengaturan Gradle khusus Termux

`aapt2` bawaan SDK berarsitektur x86 dan tidak jalan di HP. Arahkan Gradle ke `aapt2` milik Termux lewat file global (bukan file di dalam proyek):

```
mkdir -p ~/.gradle
printf '%s\n' 'android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2' 'org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8' > ~/.gradle/gradle.properties
aapt2 version
```

### 5. Ambil proyek dan siapkan file

```
git clone https://github.com/ndregil/InChat.git ~/InChat
cd ~/InChat
echo "sdk.dir=$HOME/android-sdk" > local.properties
chmod +x gradlew
```

Salin `google-services.json` ke `app/` dan `debug.keystore` ke folder utama (lihat bagian "File yang tidak ada di repo").

### 6. Build

```
./gradlew assembleDebug
```

Build pertama bisa 10 sampai 30 menit. Jangan tutup Termux dan biarkan layar menyala selama build. Build berikutnya jauh lebih cepat.

### 7. Ambil APK

Hasilnya ada di `app/build/outputs/apk/debug/app-debug.apk`. Salin ke penyimpanan HP:

```
termux-setup-storage
cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/
```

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

| Gejala | Solusi |
| --- | --- |
| `Keystore file debug.keystore not found` | Salin atau buat `debug.keystore` di folder utama |
| `Unresolved reference default_web_client_id` | Salin `google-services.json` ke `app/` |
| `Syntax error: ")" unexpected` dari AAPT2 (Termux) | Isi `~/.gradle/gradle.properties` (langkah 4), lalu `./gradlew --stop` |
| `CANNOT LINK EXECUTABLE aapt2` (Termux) | `pkg upgrade -y` lalu `pkg reinstall aapt2 -y` |
| `Daemon disappeared` atau kehabisan memori | Sesuaikan `-Xmx` di `~/.gradle/gradle.properties`, tutup aplikasi lain |
| `./gradlew` langsung selesai tanpa pesan | `rm gradlew gradlew.bat`, lalu `gradle wrapper` |

## Lisensi

Lihat file `LICENSE`.
