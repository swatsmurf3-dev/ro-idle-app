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
        maven { url = uri("https://maven.mozilla.org/maven2/") }
        // ADB inalámbrico emparejado para leer Chrome en el segundo dispositivo.
        maven("https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\.MuntashirAkon.*") }
        }
    }
}

rootProject.name = "ro-idle-app"

include(":app")
// El protocolo y la lógica: Kotlin puro, con sus pruebas (gradle -p nucleo test).
includeBuild("nucleo")
// La caza sin Android (v1.307, fase 11.1 del plan): lo que conecta y juega las cuentas, para el celular y el servidor (gradle -p caza test).
includeBuild("caza")
