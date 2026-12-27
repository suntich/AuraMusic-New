pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "AuraMusic"

include(
  ":app",
  ":core:liquidglass",
  ":core:taglib",
  ":core:lyrics-ttml",
  ":core:plugin-lyrico",
  ":core:automix-ai",
  ":core:audio-engine",
)

// Route A is an explicit, local-only build. No upstream source is fetched by normal builds.
val privateAmllDir = providers.gradleProperty("privateAmllDir")
check(!providers.gradleProperty("publicDistribution").isPresent || !privateAmllDir.isPresent) {
  "Public distribution must use the standard AuraMusic lyrics renderer."
}
if (privateAmllDir.isPresent) include(":private-renderer")
