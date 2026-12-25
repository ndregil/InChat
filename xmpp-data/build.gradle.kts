plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.kotlin.android)
}

android {
  namespace = "com.ndregil.inchat.xmppdata"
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
}

dependencies {
  api(project(":i18n"))
  api(project(":core"))
  api(platform(libs.firebase.bom))
  api(libs.firebase.messaging)
  implementation(libs.firebase.firestore)
  api(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  api(libs.androidx.lifecycle.viewmodel.compose)
  api(libs.androidx.work.runtime.ktx)
  implementation(libs.converter.moshi)
  api(libs.okhttp)
  implementation(libs.retrofit)
  api(libs.stream.webrtc)
  api(libs.smack.android) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.extensions) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.experimental) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.im) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.tcp) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.omemo) {
    exclude(group = "xpp3", module = "xpp3")
  }
  api(libs.smack.omemo.signal) {
    exclude(group = "xpp3", module = "xpp3")
    exclude(group = "org.whispersystems", module = "signal-protocol-java")
    exclude(group = "com.google.protobuf", module = "protobuf-java")
  }
  implementation("org.whispersystems:curve25519-java:0.4.1")
  api(files("${rootProject.projectDir}/app/libs/signal-protocol-java-shaded-2.6.2.jar"))
}

configurations.configureEach {
  exclude(group = "com.google.protobuf", module = "protobuf-java")
}
