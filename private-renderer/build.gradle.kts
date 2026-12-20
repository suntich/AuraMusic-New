plugins { alias(libs.plugins.android.library); alias(libs.plugins.kotlin.compose) }
val checkout=file(providers.gradleProperty("privateAmllDir").get())
require(checkout.resolve("LICENSE-NOTICE.md").isFile && checkout.resolve("amll/src/main/java").isDirectory) { "Expected the pinned amll-android checkout with licensing notice" }
android {
  namespace="dev.yaqmc.amll"
  compileSdk { version=release(37){minorApiLevel=2} }
  defaultConfig {minSdk=26}
  compileOptions { sourceCompatibility=JavaVersion.VERSION_11;targetCompatibility=JavaVersion.VERSION_11 }
  buildFeatures {compose=true}
  sourceSets["main"].kotlin.srcDir(checkout.resolve("amll/src/main/java"))
  sourceSets["main"].manifest.srcFile(checkout.resolve("amll/src/main/AndroidManifest.xml"))
}
dependencies {
  implementation(platform(libs.androidx.compose.bom));implementation(libs.androidx.compose.material3)
  implementation(project(":core:liquidglass"))
}
