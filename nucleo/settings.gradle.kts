// El núcleo es Kotlin puro (sin Android): protocolo y lógica, con sus pruebas.
// Se compila solo (gradle -p nucleo test) o como build incluido por la app.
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

rootProject.name = "nucleo"
