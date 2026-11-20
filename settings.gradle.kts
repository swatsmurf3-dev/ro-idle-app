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

rootProject.name = "ro-idle-app"

include(":app")
// El protocolo y la lógica: Kotlin puro, con sus pruebas (gradle -p nucleo test).
includeBuild("nucleo")
