plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "com.ndregil.inchat.featurechat"
  compileSdk = 35

  defaultConfig {
    minSdk = 24
    consumerProguardFiles("consumer-rules.pro")
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlinOptions {
    jvmTarget = "11"
    freeCompilerArgs += listOf("-Xbackend-threads=2")
  }
  buildFeatures {
    compose = true
  }
}

dependencies {
  api(project(":i18n"))
  api(project(":core"))
  api(project(":xmpp-data"))
  api(project(":ui-components"))
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation("com.google.guava:guava:33.3.1-android")
}

configurations.configureEach {
  exclude(group = "com.google.protobuf", module = "protobuf-java")
}
