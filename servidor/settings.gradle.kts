// El programa del servidor (v1.311, fase 11.2 del plan): la caza del celular, sin pantalla, en una máquina de Google Cloud. Se compila y se
// prueba solo (gradle -p servidor test) y sale como un solo archivo (gradle -p servidor jarDelServidor: build/salida/roidle-servidor.jar).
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

rootProject.name = "servidor"

// El núcleo y la caza: lo mismo que usa la app.
includeBuild("../nucleo")
includeBuild("../caza")
