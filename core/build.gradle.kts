plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.ndregil.inchat.core"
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
  api(libs.androidx.core.ktx)
  api(libs.androidx.datastore.preferences)
  api(libs.androidx.room.ktx)
  api(libs.androidx.room.runtime)
  api(libs.kotlinx.coroutines.android)
  api(libs.kotlinx.coroutines.core)
  api(libs.moshi.kotlin)
  "ksp"(libs.androidx.room.compiler)
}

ksp {
  arg("room.schemaLocation", "${rootProject.projectDir}/app/schemas")
}
