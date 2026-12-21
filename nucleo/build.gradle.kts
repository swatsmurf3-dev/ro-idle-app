plugins {
    kotlin("jvm") version "2.0.21"
    // Lo que las pruebas usan para hacer de juego (ServidorFalso): también lo usan las pruebas del servidor (v1.312).
    `java-test-fixtures`
}

group = "roidle"
version = "1"

// Bytecode de Java 17 (lo que pide Android), con el JDK que haya: aquí 21, en el CI 17.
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
    // Android trae org.json de serie; en la JVM (pruebas) viene de aquí. La app lo excluye.
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
    // La copia con la que se adaptó la app (v1.273, herramientas/adaptar.py --marcar): AdaptacionV273Test la compara con juego.json.
    inputs.dir("../herramientas/adaptacion").withPropertyName("adaptacion").optional()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// Los tiers de las builds (v1.298): `gradle -p nucleo tiersDeBuilds` los calcula otra vez (unos minutos) y los deja en
// src/main/resources/roidle/nucleo/tiers-de-builds.json; con `--args=--si-cambiaron`, solo si ya no están al día.
tasks.register<JavaExec>("tiersDeBuilds") {
    group = "roidle"
    description = "Calcula los tiers de las builds (TiersDeBuilds) y los guarda en los recursos del núcleo."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("roidle.nucleo.GenerarTiersDeBuildsKt")
    workingDir = projectDir
    maxHeapSize = "3g"
}
