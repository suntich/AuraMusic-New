plugins { alias(libs.plugins.android.library); alias(libs.plugins.kotlin.compose) }
val checkout=file(providers.gradleProperty("privateAmllDir").get())
val pinnedRevision=providers.exec { commandLine("git","-C",checkout.absolutePath,"rev-parse","HEAD") }.standardOutput.asText.get().trim()
require(pinnedRevision=="1a3e2c413af96001b0e2c01684e60437ba1438c2") { "Private renderer checkout does not match reviewed revision" }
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
