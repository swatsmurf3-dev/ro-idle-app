// La caza sin Android (v1.307, fase 11.1 del plan): lo que conecta y juega las cuentas, para el celular y para el servidor.
// Kotlin puro, como el núcleo. Se compila sola (gradle -p caza test) o como build incluido por la app.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "caza"

// El núcleo (protocolo y lógica), el mismo que usa la app.
includeBuild("../nucleo")
