package roidle.app

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v1.263 (Angel, a «¿Quito de la app las dos builds del Ensemble (Bardo y Bailarina) y paso a la de Tambor Ensordecedor a quien las
 * siga?»: «Si»). La build guardada que se quitó pasa a la que la reemplaza, elegida igual que antes (por ti o por la app), y al
 * entrar se anota una vez.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuildQuitadaV263Test {
    private val c: Context get() = RuntimeEnvironment.getApplication()
    private fun prefs() = c.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private fun nombre(id: String) = Registro.datos.builds.first { it.id == id }.nombre

    @Test fun laDelEnsembleQueElegisteTuPasaALaDeTambor() {
        prefs().edit().putString("build:juglar", "bardo-ensemble").commit()
        assertEquals("bardo-tambor", Preferencias.buildGuardada(c, "Juglar"))
        assertEquals("bardo-tambor", prefs().getString("build:juglar", null))
        assertTrue(Preferencias.buildElegidaPorTi(c, "Juglar"))
        val (b, aviso) = Preferencias.resolverBuild(c, "Juglar", "Bard", 60, null)
        assertEquals("bardo-tambor", b?.id)
        assertEquals("Build: «Bardo — Ensemble (dúos)» ya no está en la app; Juglar sigue «${nombre("bardo-tambor")}», la que la reemplaza. " +
            "Lo que ya aprendió no se reinicia.", aviso)
        // Se anota una vez.
        val otraVez = Preferencias.resolverBuild(c, "Juglar", "Bard", 60, null)
        assertEquals("bardo-tambor", otraVez.first?.id)
        assertNull(otraVez.second)
    }

    @Test fun laQueEligioLaAppSigueSiendoDeLaApp() {
        prefs().edit().putString("build:danzarina", "odalisca-ensemble").putBoolean("build_auto:danzarina", true).commit()
        assertEquals("odalisca-tambor", Preferencias.build(c, "Danzarina"))
        assertFalse(Preferencias.buildElegidaPorTi(c, "Danzarina"))
        val (b, aviso) = Preferencias.resolverBuild(c, "Danzarina", "Dancer", 60, null)
        assertEquals("odalisca-tambor", b?.id)
        assertEquals("Build: «Bailarina — Ensemble (dúos)» ya no está en la app; Danzarina sigue «${nombre("odalisca-tambor")}», la que la " +
            "reemplaza. Lo que ya aprendió no se reinicia.", aviso)
    }

    @Test fun laDeVersionesViejasTambienYLasDemasNoCambian() {
        prefs().edit().putString("build", "bardo-ensemble").commit()
        assertEquals("bardo-tambor", Preferencias.buildGuardada(c, "Otro"))
        assertNull(prefs().getString("build", null))
        prefs().edit().putString("build:trovador", "bardo-bragi").commit()
        assertEquals("bardo-bragi", Preferencias.buildGuardada(c, "Trovador"))
        assertNull(Preferencias.resolverBuild(c, "Trovador", "Bard", 60, null).second)
    }

    @Test fun siEligesOtraAntesDeEntrarNoSeAnota() {
        prefs().edit().putString("build:cantora", "bardo-ensemble").commit()
        assertEquals("bardo-tambor", Preferencias.build(c, "Cantora"))
        Preferencias.guardarBuild(c, "Cantora", "bardo-bragi")
        val (b, aviso) = Preferencias.resolverBuild(c, "Cantora", "Bard", 60, null)
        assertEquals("bardo-bragi", b?.id)
        assertNull(aviso)
    }
}
