package roidle.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

/** Los iconos Lucide (ISC) ya armados, por nombre y grosor de trazo. */
object Lucide {
    private val armados = HashMap<Pair<String, Float>, ImageVector>()

    fun vector(nombre: String, trazo: Float = 2f): ImageVector = synchronized(armados) {
        armados.getOrPut(nombre to trazo) {
            val trazos = TRAZOS_LUCIDE[nombre] ?: TRAZOS_LUCIDE.getValue("circle-help")
            ImageVector.Builder(name = nombre, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
                trazos.forEach { d ->
                    addPath(pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.White), strokeLineWidth = trazo,
                        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
                }
            }.build()
        }
    }
}

/** Un icono Lucide de [tam] dp en [color] ([trazo]: grosor en unidades de 24, como el stroke-width del SVG). */
@Composable
fun Icono(nombre: String, color: Color, tam: Float = 24f, modifier: Modifier = Modifier, trazo: Float = 2f, descripcion: String? = null) {
    val v = remember(nombre, trazo) { Lucide.vector(nombre, trazo) }
    Image(painter = rememberVectorPainter(v), contentDescription = descripcion, colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(tam.dp))
}

/**
 * El icono de cada clase (sin sprites, decisión del usuario). Espadachín `sword`, Pistolero `crosshair` y Sacerdote `cross` son los
 * del diseño; para las demás, la familia: Mago `wand-sparkles`, Arquero `target` (Bardo y Bailarina `music`), Mercader `store`
 * (Herrero `hammer`, Alquimista `flask-conical`), Ladrón `venetian-mask`, Ninja `star`, Taekwon `footprints` y Aprendiz `user`.
 * [clase]: el nombre en inglés de [roidle.nucleo.SeguirBuild.CLASES] (las trascendidas ya llegan como su clase base).
 */
fun iconoDeClase(clase: String?): String = when (clase) {
    "Swordman", "Knight", "Crusader" -> "sword"
    "Gunslinger" -> "crosshair"
    "Acolyte", "Priest", "Monk" -> "cross"
    "Mage", "Wizard", "Sage" -> "wand-sparkles"
    "Archer", "Hunter" -> "target"
    "Bard", "Dancer" -> "music"
    "Merchant" -> "store"
    "Blacksmith" -> "hammer"
    "Alchemist" -> "flask-conical"
    "Thief", "Assassin", "Rogue" -> "venetian-mask"
    "Ninja" -> "star"
    "Taekwon", "Star_Gladiator", "Soul_Linker" -> "footprints"
    else -> "user"
}
