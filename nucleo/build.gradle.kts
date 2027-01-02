import java.util.zip.GZIPInputStream

plugins {
    kotlin("jvm") version "2.0.21"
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

// «Ver en vivo» (v1.348): el classpath para correr el arnés (ArnesEnVivo, en las pruebas) desde `herramientas/en-vivo/probar.js`, que lo
// enfrenta con la página real del juego en Chromium. Queda en build/arnes-en-vivo.cp.
tasks.register("cpDelArnes") {
    group = "roidle"
    description = "Deja en build/arnes-en-vivo.cp el classpath para correr ArnesEnVivo (lo usa herramientas/en-vivo/probar.js)."
    dependsOn("testClasses")
    val salida = layout.buildDirectory.file("arnes-en-vivo.cp")
    val cp = sourceSets["test"].runtimeClasspath
    outputs.file(salida)
    doLast { salida.get().asFile.writeText(cp.asPath) }
}


// RO Control (2-ene-2027): inspección del tráfico y edición de la config del Bot.
// Los fuentes se conservan comprimidos en el repo y se expanden antes de compilar el núcleo.
val controlMiradaPayload = layout.projectDirectory.file("control-remoto/MiradaDeTablet.kt.gz")
val controlClicksPayload = layout.projectDirectory.file("control-remoto/ClicksEnElBot.kt.gz")
val controlTestPayload = layout.projectDirectory.file("control-remoto/MiradaDeTabletTest.kt.gz")
val controlGeneratedMain = layout.buildDirectory.dir("generated/source/controlRemoto/main/kotlin")
val controlGeneratedTest = layout.buildDirectory.dir("generated/source/controlRemoto/test/kotlin")

val materializarControlRemoto = tasks.register("materializarControlRemoto") {
    inputs.files(controlMiradaPayload, controlClicksPayload, controlTestPayload)
    outputs.dirs(controlGeneratedMain, controlGeneratedTest)
    doLast {
        val fuentes = listOf(
            controlMiradaPayload.asFile to controlGeneratedMain.get()
                .file("roidle/nucleo/MiradaDeTablet.kt").asFile,
            controlClicksPayload.asFile to controlGeneratedMain.get()
                .file("roidle/nucleo/ClicksEnElBot.kt").asFile,
            controlTestPayload.asFile to controlGeneratedTest.get()
                .file("roidle/nucleo/MiradaDeTabletTest.kt").asFile
        )
        for ((comprimido, salida) in fuentes) {
            salida.parentFile.mkdirs()
            GZIPInputStream(comprimido.inputStream()).use { entrada ->
                salida.outputStream().use { salidaStream -> entrada.copyTo(salidaStream) }
            }
        }
    }
}

kotlin.sourceSets.getByName("main").kotlin.srcDir(controlGeneratedMain)
kotlin.sourceSets.getByName("test").kotlin.srcDir(controlGeneratedTest)
tasks.configureEach {
    if (name == "compileKotlin" || name == "compileTestKotlin") {
        dependsOn(materializarControlRemoto)
    }
}
