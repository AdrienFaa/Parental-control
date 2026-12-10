pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Nom provisoire : le nom définitif de l'app n'est pas encore choisi.
rootProject.name = "parental-control"

include(":app-child")
include(":app-parent")
include(":core:model")
include(":core:ui")
include(":core:crypto")
include(":core:sync")
include(":core:sync-android")
include(":core:presentation")
include(":child:capture")
include(":child:detection")

// Relais local (MVP) : tourne sur le PC de développement, déployable plus tard en UE.
include(":server")
