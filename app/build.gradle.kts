import java.util.zip.GZIPInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val corrida = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "roidle.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "roidle.app"
        minSdk = 26
        targetSdk = 34
        versionCode = corrida
        versionName = "1.$corrida"
    }

    // Firma fija dentro del repo: así cada APK nuevo se instala encima del anterior.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        // En las compilaciones de CI, RO Control se instala como app separada para no sustituir RO Idle.
        all {
            if (System.getenv("PRUEBA_CONTROL") != null) applicationIdSuffix = ".control"
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        // La que se publica en Releases (v1.267): no se puede depurar (con un cable, la de prueba dejaba leer sus datos, las cuentas
        // incluidas). La misma firma, para que se instale encima de las de antes. Sin achicar el código: nada cambia de cómo anda.
        release {
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            isMinifyEnabled = false
        }
    }

    // La revisión de lint de la compilación final no anda con el núcleo como build incluido (AGP 8.5: «Could not find jar for project
    // :nucleo»). La de prueba, la que se publicaba hasta la v1.266, nunca la tuvo: queda igual que antes.
    lint {
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // La interfaz «noche y oro» (v1.201) está hecha con Jetpack Compose.
    buildFeatures {
        compose = true
    }

    // Las capturas de verificación (app/src/test, con Robolectric) leen las fuentes y los recursos de verdad.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            }
        }
    }
}

// Conscrypt para Android publica un Provider que Robolectric intenta cargar por ServiceLoader,
// pero su JNI de Android no está disponible en la JVM de las pruebas. Se mantiene en el APK;
// solo se excluye del classpath de ejecución de los tests.
configurations.configureEach {
    // AGP nombra el classpath de pruebas "debugUnitTestRuntimeClasspath" (no "testDebug...").
    // Robolectric no puede cargar el JNI Android de Conscrypt desde la JVM anfitriona.
    if (name.contains("UnitTest", ignoreCase = true) && name.endsWith("RuntimeClasspath")) {
        exclude(group = "org.conscrypt", module = "conscrypt-android")
    }
}

// El código de RO Control se guarda comprimido; se expande como fuente Kotlin antes de compilar.
val controlRemotoPayload = layout.projectDirectory.file("control-remoto/ControlRemotoActivity.kt.gz")
val controlRemotoGenerated = layout.buildDirectory.dir("generated/source/controlRemoto/main/java")
val materializarControlRemoto = tasks.register("materializarControlRemoto") {
    inputs.file(controlRemotoPayload)
    outputs.dir(controlRemotoGenerated)
    doLast {
        val salida = controlRemotoGenerated.get()
            .file("roidle/app/ControlRemotoActivity.kt").asFile
        salida.parentFile.mkdirs()
        GZIPInputStream(controlRemotoPayload.asFile.inputStream()).use { entrada ->
            salida.outputStream().use { salidaStream -> entrada.copyTo(salidaStream) }
        }
    }
}

android.sourceSets.getByName("main").java.srcDir(controlRemotoGenerated)
tasks.configureEach {
    if (name.startsWith("compile") && name.endsWith("Kotlin")) {
        dependsOn(materializarControlRemoto)
    }
}

dependencies {
    implementation("roidle:nucleo") {
        exclude(group = "org.json") // Android ya trae org.json
    }
    implementation("roidle:caza") {
        exclude(group = "org.json")
    }
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Control remoto mediante ADB por Wi-Fi y Chrome DevTools.
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("com.github.MuntashirAkon:sun-security-android:1.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("androidx.security:security-crypto:1.0.0")
    // «Ver en vivo» (v1.348): correr un guion antes que la página del juego y hablar con ella por mensajes.
    implementation("androidx.webkit:webkit:1.11.0")
    // La ficha de un personaje, de un teléfono al otro (v1.386: un grupo en dos teléfonos se maneja desde el que lo lleva).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    val compose = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(compose)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Solo para las capturas de verificación (gradle :app:testDebugUnitTest); no van en el APK.
    testImplementation(compose)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
}
