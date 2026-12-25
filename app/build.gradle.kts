import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}


// Force build refresh
android {
  namespace = "com.ndregil.inchat"
  compileSdk = 35
  
  defaultConfig {
    applicationId = "com.ndregil.inchat"
    minSdk = 24
    targetSdk = 35
    versionCode = 18
    versionName = "1.8.2"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    multiDexEnabled = true
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlinOptions {
    jvmTarget = "11"
    freeCompilerArgs += listOf("-Xbackend-threads=4")
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      isReturnDefaultValues = true
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  sourceSets {
    getByName("androidTest").assets.srcDir("$projectDir/schemas")
    getByName("debug").assets.srcDir("$projectDir/schemas")
  }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(project(":i18n"))
  implementation(project(":core"))
  implementation(project(":xmpp-data"))
  implementation(project(":ui-components"))
  implementation(project(":feature-feed-settings"))
  implementation(project(":feature-chat"))

  implementation(libs.androidx.lifecycle.process)
  // CameraX replaced by WebRTC CameraVideoCapturer / SurfaceViewRenderer
  // val cameraxVersion = "1.3.4"
  // implementation("androidx.camera:camera-core:$cameraxVersion")
  // implementation("androidx.camera:camera-camera2:$cameraxVersion")
  // implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
  // implementation("androidx.camera:camera-view:$cameraxVersion")
  // implementation("com.google.guava:guava:33.3.1-android")
  // implementation(libs.accompanist.permissions) // Unused in source; commented out to reduce APK size and build time
  // implementation(libs.androidx.navigation.compose) // Unused in source; commented out to reduce APK size
  // implementation(libs.logging.interceptor)
  // implementation(libs.protobuf.java) // Replaced by shaded protobuf inside signal-protocol-java-shaded-2.6.2.jar to avoid VerifyError with Firebase protobuf-javalite
  testImplementation(platform(libs.firebase.bom))
  testImplementation(libs.firebase.firestore)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}

configurations.configureEach {
  exclude(group = "com.google.protobuf", module = "protobuf-java")
}
