plugins {
    kotlin("jvm") version "2.0.21"
}

group = "roidle"
version = "1"

// Bytecode de Java 17 (lo que pide Android), como el núcleo.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Lo que la caza muestra hacia afuera usa los tipos del núcleo (la sesión, la red).
    api("roidle:nucleo")
    // La conexión con el juego (WebSocket y archivos).
    api("com.squareup.okhttp3:okhttp:4.12.0")
    // Android trae org.json de serie; en la JVM (servidor y pruebas) viene de aquí. La app lo excluye.
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    // Un servidor de WebSocket de mentira, para probar la conexión sin el juego.
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

tasks.test {
    useJUnit()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
