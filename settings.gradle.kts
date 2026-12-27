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

check(!providers.gradleProperty("privateAmllDir").isPresent) {
  "This branch only supports the native AuraMusic lyrics renderer."
}
