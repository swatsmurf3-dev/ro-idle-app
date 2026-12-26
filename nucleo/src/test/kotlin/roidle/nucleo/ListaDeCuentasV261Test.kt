package roidle.nucleo

import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.261: las cuentas en texto para guardarlas (la lista y la tabla) y pegarlas de vuelta. */
class ListaDeCuentasV261Test {
    private val utc = ZoneOffset.UTC
    private val creada = ZonedDateTime.of(2026, 12, 16, 15, 0, 0, 0, utc).toInstant().toEpochMilli()
    private val hoy = ZonedDateTime.of(2026, 12, 17, 9, 30, 0, 0, utc).toInstant().toEpochMilli()

    private val principal = ListaDeCuentas.Fila("tomas_san4513", "K7mPq2xRt9Lb", "Wynlavain", "Cuenta 1 · Grupo 1", clase = "Caballero", nivel = 58)
    private val acompanante = ListaDeCuentas.Fila("lucia_mor2231", "0042", "", "Cuenta 2 · Grupo 1")
    private val creadaSinPersonaje = ListaDeCuentas.Fila("ana_rui7781", "Zq3Lm8Pw2Kx", ListaDeCuentas.SIN_CREAR, "Falta su personaje",
        "tu.correo@gmail.com", "Ana Ruiz", "+1 (212) 555-0142", creada)
    private val todas = listOf(principal, acompanante, creadaSinPersonaje)

    @Test
    fun `la lista, para las notas`() {
        assertEquals("""
            RO Idle · 3 cuentas · copiadas el 17 dic 2026

            1. Wynlavain · Caballero · Nv 58
            Cuenta 1 · Grupo 1
            Usuario: tomas_san4513
            Contraseña: K7mPq2xRt9Lb
            Personaje: Wynlavain

            2. Cuenta 2 · Grupo 1
            Usuario: lucia_mor2231
            Contraseña: 0042
            Personaje: (el primero de la cuenta)

            3. Falta su personaje
            Usuario: ana_rui7781
            Contraseña: Zq3Lm8Pw2Kx
            Personaje: (todavía sin crear)
            Correo: tu.correo@gmail.com
            Nombre: Ana Ruiz
            Teléfono: +1 (212) 555-0142
            Creada con la app: 16 dic 2026
        """.trimIndent(), ListaDeCuentas.lista(todas, hoy, utc))
        assertTrue(ListaDeCuentas.lista(listOf(principal), zona = utc).startsWith("RO Idle · 1 cuenta\n\n1. Wynlavain · Caballero · Nv 58\nCuenta 1 · Grupo 1\n"))
        // Sin saber todavía su clase y su nivel (v1.377), su personaje a secas; sin nada, dónde la usa la app.
        fun primera(f: ListaDeCuentas.Fila) = ListaDeCuentas.lista(listOf(f), zona = utc).split('\n').drop(2).takeWhile { !it.startsWith("Usuario") }
        assertEquals(listOf("1. Wynlavain", "Cuenta 1 · Grupo 1"), primera(principal.copy(clase = "", nivel = 0)))
        assertEquals(listOf("1. Cuenta 1 · Grupo 1"), primera(principal.copy(personaje = "2", clase = "", nivel = 0)))
        assertEquals(listOf("1."), primera(ListaDeCuentas.Fila("tomas_san4513", "K7mPq2xRt9Lb")))
    }

    @Test
    fun `la tabla, para una hoja de cálculo`() {
        val filas = ListaDeCuentas.tabla(todas, utc).split('\n')
        assertEquals("Usuario\tContraseña\tPersonaje\tClase\tNivel\tUso\tCorreo\tNombre\tTeléfono\tCreada", filas[0])
        // El nivel, sin apóstrofo: la hoja lo toma como número y se puede ordenar por él.
        assertEquals("tomas_san4513\tK7mPq2xRt9Lb\tWynlavain\tCaballero\t58\tCuenta 1 · Grupo 1\t\t\t\t", filas[1])
        // Solo cifras: con apóstrofo, para que la hoja no le quite los ceros.
        assertEquals("lucia_mor2231\t'0042\t\t\t\tCuenta 2 · Grupo 1\t\t\t\t", filas[2])
        // El teléfono empieza con +: con apóstrofo, para que la hoja no lo tome como fórmula. El día, como fecha.
        assertEquals("ana_rui7781\tZq3Lm8Pw2Kx\t(todavía sin crear)\t\t\tFalta su personaje\ttu.correo@gmail.com\tAna Ruiz\t'+1 (212) 555-0142\t2026-12-16",
            filas[3])
        assertEquals(4, filas.size)
        // Todas las filas con las 10 columnas.
        assertTrue(filas.all { it.count { ch -> ch == '\t' } == 9 })
    }

    @Test
    fun `lo que la hoja cambiaría va como texto`() {
        fun contrasenaEnLaTabla(c: String) = ListaDeCuentas.tabla(listOf(ListaDeCuentas.Fila("user_1234", c)), utc).split('\n')[1].split('\t')[1]
        listOf("=SUMA(A1)", "+57abc", "-abc", "@abc", "'abc", "12:30", "3/4", "1e5", "50%", "\$10", "TRUE", "falso", "000123").forEach {
            assertEquals("'$it", contrasenaEnLaTabla(it), it)
        }
        listOf("abc123", "Zq3Lm8Pw2Kx", "a=b", "(hola)").forEach { assertEquals(it, contrasenaEnLaTabla(it), it) }
    }

    @Test
    fun `lo copiado vuelve igual`() {
        val esperadas = listOf(
            ListaDeCuentas.Leida("tomas_san4513", "K7mPq2xRt9Lb", "Wynlavain"),
            ListaDeCuentas.Leida("lucia_mor2231", "0042", ""),
            ListaDeCuentas.Leida("ana_rui7781", "Zq3Lm8Pw2Kx", ""),
        )
        assertEquals(esperadas, ListaDeCuentas.leer(ListaDeCuentas.lista(todas, hoy, utc)))
        assertEquals(esperadas, ListaDeCuentas.leer(ListaDeCuentas.tabla(todas, utc)))
        // Con los saltos de línea de Windows, igual.
        assertEquals(esperadas, ListaDeCuentas.leer(ListaDeCuentas.lista(todas, hoy, utc).replace("\n", "\r\n")))
    }

    @Test
    fun `el bloque de «Copiar todo» de una cuenta creada`() {
        val bloque = "Usuario: ana_rui7781\nContraseña: Zq3Lm8Pw2Kx\nPersonaje: (todavía sin crear)\nNombre: Ana Ruiz\n" +
            "Teléfono: +1 (212) 555-0142\nCorreo: tu.correo@gmail.com"
        assertEquals(listOf(ListaDeCuentas.Leida("ana_rui7781", "Zq3Lm8Pw2Kx", "")), ListaDeCuentas.leer(bloque))
    }

    @Test
    fun `filas copiadas de una hoja de cálculo, sin los títulos`() {
        // Lo que da copiar celdas de la hoja: sin apóstrofos, una fila por línea y una columna por tabulador.
        val celdas = "tomas_san4513\tK7mPq2xRt9Lb\tWynlavain\tCuenta 1 · Grupo 1\nlucia_mor2231\t0042\t\tCuenta 2 · Grupo 1\n"
        assertEquals(listOf(ListaDeCuentas.Leida("tomas_san4513", "K7mPq2xRt9Lb", "Wynlavain"), ListaDeCuentas.Leida("lucia_mor2231", "0042", "")),
            ListaDeCuentas.leer(celdas))
        // Con los títulos en otro orden, cada dato sale de su columna.
        val otroOrden = "Personaje\tContraseña\tUsuario\nWynlavain\tK7mPq2xRt9Lb\ttomas_san4513"
        assertEquals(listOf(ListaDeCuentas.Leida("tomas_san4513", "K7mPq2xRt9Lb", "Wynlavain")), ListaDeCuentas.leer(otroOrden))
    }

    @Test
    fun `una cuenta por línea, usuario y contraseña`() {
        val texto = "tomas_san4513:K7mPq2xRt9Lb\nlucia_mor2231 | 0042\nana_rui7781;Zq3Lm8Pw2Kx\n"
        assertEquals(listOf("tomas_san4513" to "K7mPq2xRt9Lb", "lucia_mor2231" to "0042", "ana_rui7781" to "Zq3Lm8Pw2Kx"),
            ListaDeCuentas.leer(texto).map { it.usuario to it.contrasena })
        // Una frase cualquiera no es una cuenta.
        listOf("Hola: como estas", "hola amigo", "nos vemos mañana a las 5", "", "https://roclassicidle.com.br/es").forEach {
            assertEquals(emptyList(), ListaDeCuentas.leer(it), it)
        }
    }

    @Test
    fun `notas escritas a mano`() {
        val notas = """
            Mis cuentas del RO
            - **Usuario:** tomas_san4513
            - **Contraseña:** K7m:Pq2 xRt9
            1. User: lucia_mor2231
            2. Password: 0042
            Personagem: Elenwe

            usuario: sin_contrasena
            Cuenta: ana_rui7781
            Clave: Zq3Lm8Pw2Kx
        """.trimIndent()
        assertEquals(listOf(
            ListaDeCuentas.Leida("tomas_san4513", "K7m:Pq2 xRt9", ""),
            ListaDeCuentas.Leida("lucia_mor2231", "0042", "Elenwe"),
            ListaDeCuentas.Leida("ana_rui7781", "Zq3Lm8Pw2Kx", ""),
        ), ListaDeCuentas.leer(notas))
    }

    @Test
    fun `cada usuario una sola vez`() {
        val dos = "Usuario: tomas_san4513\nContraseña: primera\n\nUsuario: TOMAS_SAN4513\nContraseña: segunda"
        assertEquals(listOf(ListaDeCuentas.Leida("tomas_san4513", "primera", "")), ListaDeCuentas.leer(dos))
    }

    @Test
    fun `juntar deja una por usuario y completa lo que falta`() {
        val juntas = ListaDeCuentas.juntar(listOf(
            ListaDeCuentas.Fila(" tomas_san4513 ", "K7mPq2xRt9Lb", "2", "Cuenta 1 · Grupo 1"),
            ListaDeCuentas.Fila("lucia_mor2231", "", "Elenwe", "Cuenta 2 · Grupo 1"),
            ListaDeCuentas.Fila("Tomas_San4513", "vieja", "Wynlavain", "Sin usar", "tu.correo@gmail.com", "Tomás San", "+1 (212) 555-0101", creada),
            ListaDeCuentas.Fila("ana_rui7781", "Zq3Lm8Pw2Kx", ListaDeCuentas.SIN_CREAR, "Falta su personaje"),
            ListaDeCuentas.Fila("ana_rui7781", "Zq3Lm8Pw2Kx", "", "En el perfil «Noche»"),
        ))
        assertEquals(listOf(
            // La primera manda (la contraseña y el uso); el nombre del personaje y los datos del registro vienen de la creada.
            ListaDeCuentas.Fila("tomas_san4513", "K7mPq2xRt9Lb", "Wynlavain", "Cuenta 1 · Grupo 1", "tu.correo@gmail.com", "Tomás San", "+1 (212) 555-0101", creada),
            ListaDeCuentas.Fila("ana_rui7781", "Zq3Lm8Pw2Kx", ListaDeCuentas.SIN_CREAR, "Falta su personaje"),
        ), juntas)
    }

    @Test
    fun `un dato con saltos de línea no rompe la lista ni la tabla`() {
        val rara = ListaDeCuentas.Fila("user_1234", "abc\tdef", "Nyx", "Sin usar", nombre = "Ana\nRuiz")
        assertTrue("Nombre: Ana Ruiz" in ListaDeCuentas.lista(listOf(rara), zona = utc))
        val tabla = ListaDeCuentas.tabla(listOf(rara), utc).split('\n')
        assertEquals(2, tabla.size)
        assertEquals(listOf(ListaDeCuentas.Leida("user_1234", "abc def", "Nyx")), ListaDeCuentas.leer(ListaDeCuentas.tabla(listOf(rara), utc)))
    }

    @Test
    fun `el día como lo muestra la app`() {
        assertEquals("16 dic 2026", ListaDeCuentas.dia(creada, utc))
        assertEquals("1 ene 2027", ListaDeCuentas.dia(ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, utc).toInstant().toEpochMilli(), utc))
    }
}
