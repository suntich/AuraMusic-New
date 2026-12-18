plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.aura.taglib"
  compileSdk { version = release(37) { minorApiLevel = 2 } }

  defaultConfig {
    minSdk = 24
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.documentfile)
  implementation(libs.kyant.taglib)
  implementation(libs.kotlinx.coroutines.android)
}
