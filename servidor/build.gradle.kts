plugins {
    kotlin("jvm") version "2.0.21"
}

group = "roidle"
version = "1"

// Bytecode de Java 17, como el núcleo y la caza: corre con el Java 17 (o más nuevo) de la máquina.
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
    // La caza, la misma del celular (con el núcleo y OkHttp).
    implementation("roidle:caza")
    // Lo que el servidor guarda aparte (las alertas de tus cuentas), en JSON como en el celular.
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    // El juego de mentira (v1.312): los paquetes del juego que arman las pruebas del núcleo, en esta máquina.
    testImplementation(testFixtures("roidle:nucleo"))
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

// La versión que dice el programa y con la que se presenta al juego («RoIdleApp/1.295 (Servidor)»): la de la corrida de GitHub que lo
// compila, como el APK (versionName «1.295»). Compilado a mano, «dev» (o la que se le diga: -PversionDelServidor=1.295).
val versionDelServidor = (findProperty("versionDelServidor") as String?)?.takeIf { it.isNotBlank() }
    ?: System.getenv("GITHUB_RUN_NUMBER")?.takeIf { it.isNotBlank() }?.let { "1.$it" }
    ?: "dev"

// Un solo archivo con todo lo que necesita (la caza, el núcleo con los datos del juego, OkHttp y org.json): java -jar roidle-servidor.jar
val jarDelServidor by tasks.registering(Jar::class) {
    group = "build"
    description = "El programa del servidor en un solo archivo (build/salida/roidle-servidor.jar)."
    archiveFileName.set("roidle-servidor.jar")
    destinationDirectory.set(layout.buildDirectory.dir("salida"))
    manifest {
        attributes(
            "Main-Class" to "roidle.servidor.Principal",
            "Implementation-Title" to "RO Idle · servidor",
            "Implementation-Version" to versionDelServidor,
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    // Las firmas y los module-info de las bibliotecas no sirven en un archivo con todo junto.
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/*.EC", "META-INF/INDEX.LIST", "module-info.class",
        "META-INF/versions/*/module-info.class")
}

tasks.test {
    useJUnit()
    // Una prueba corre el archivo de verdad (java -jar), como en la máquina.
    dependsOn(jarDelServidor)
    systemProperty("roidle.jarDelServidor", jarDelServidor.get().archiveFile.get().asFile.absolutePath)
    // Y otra lo corre contra el juego de mentira (v1.312): con las clases de las pruebas al lado, que le cambian adónde se conecta.
    val clasesDePruebas = sourceSets.test.get().output.classesDirs
    jvmArgumentProviders += CommandLineArgumentProvider { listOf("-Droidle.clasesDePruebas=${clasesDePruebas.asPath}") }
    // Lo que midió esa prueba (la memoria del programa cazando con 4 cuentas) queda aquí; «Pruebas» lo muestra en su resumen.
    systemProperty("roidle.medidas", layout.buildDirectory.file("medidas/memoria.md").get().asFile.absolutePath)
    // Las pruebas nunca llegan al juego de verdad: todo lo que sale a internet va a un proxy que no existe. Una caza que arrancara por error
    // no conecta con nadie (lo de la propia máquina, como el juego de mentira, sí llega).
    for (protocolo in listOf("http", "https")) {
        systemProperty("$protocolo.proxyHost", "127.0.0.1")
        systemProperty("$protocolo.proxyPort", "9")
    }
    systemProperty("http.nonProxyHosts", "localhost|127.*|[::1]")
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
