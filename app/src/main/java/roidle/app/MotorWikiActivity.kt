package roidle.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.widget.*
import android.view.ViewGroup
import org.json.JSONObject
import org.json.JSONArray
import java.io.*
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Offline reference engine. Only the exact verified resource archive may execute its module. */
class MotorWikiActivity : Activity() {
    private val digest = "46234d26c00d891aaa2f51c0b463590234e771d4758ad698c87b4c8aaafb487b"
    private val archivo get() = File(filesDir, "ro-wiki-236.zip")
    private lateinit var web: WebView
    private lateinit var estado: TextView
    private lateinit var importar: Button
    private val raiz = "https://motor.roidle.invalid/"
    private val recursos = mapOf(
        "motor.js" to "cliente/ragidle/wiki/motor.js",
        "motor-dados.json" to "cliente/ragidle/wiki/motor-dados.json",
        "exemplos.json" to "cliente/ragidle/wiki/exemplos.json",
        "fichas.json" to "cliente/ragidle/fichas-de-item.json",
        "clases.json" to "cliente/ragidle/classes-dos-itens.json",
        "areas.json" to "cliente/ragidle/areas-de-skill.json",
        "mapas.json" to "cliente/ragidle/wiki/mapas.json",
        "itens.json" to "cliente/ragidle/wiki/itens.json",
        "skills.json" to "cliente/ragidle/wiki/skills.json",
        "tabelas.json" to "cliente/ragidle/wiki/tabelas.json",
        "traducciones.json" to "cliente/ragidle/i18n/es/catalogo.json"
    )
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val fila = LinearLayout(this)
        fila.addView(Button(this).apply { text="Volver"; setOnClickListener { finish() } })
        importar=Button(this).apply { text="Importar datos 236"; setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type="*/*"
            },236)
        } }
        fila.addView(importar)
        col.addView(fila)
        estado=TextView(this).apply { text="Selecciona RO-Idle-datos-236.zip. No se necesita iniciar sesión." }
        col.addView(estado)
        web=WebView(this)
        configurarUserAgentNavegador(web)
        col.addView(web,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1f))
        setContentView(col)
        web.settings.javaScriptEnabled=true
        web.settings.allowFileAccess=false
        web.settings.allowContentAccess=false
        web.settings.domStorageEnabled=false
        web.settings.setSupportMultipleWindows(false)
        web.webViewClient=object: WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            // v1.348: sin atenderlo, Android cierra la app entera, con la caza ([MotorDePaginas]).
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean =
                MotorDePaginas.seCerro(this@MotorWikiActivity, view, "Motor de la wiki", MOTOR_CAIDO)
            override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse {
                fun respuesta(tipo:String, bytes:ByteArray)=WebResourceResponse(tipo,"UTF-8",ByteArrayInputStream(bytes))
                fun denegado()=WebResourceResponse("text/plain","UTF-8",403,"Forbidden",emptyMap(),ByteArrayInputStream(byteArrayOf()))
                if(req.method!="GET" || req.url.scheme!="https" || req.url.host!="motor.roidle.invalid") return denegado()
                val path=req.url.path?.removePrefix("/") ?: return denegado()
                if(path=="index.html") return respuesta("text/html",assets.open("motor-wiki.html").use { it.readBytes() })
                if(path=="personaje.json") return respuesta("application/json",personaje().toString().toByteArray(Charsets.UTF_8))
                val entry=recursos[path] ?: return denegado()
                return try {
                    val bytes=ZipFile(archivo).use { zip -> zip.getInputStream(zip.getEntry(entry)).use { it.readBytes() } }
                    respuesta(if(path.endsWith(".js")) "application/javascript" else "application/json",bytes)
                } catch(e:Exception) { denegado() }
            }
        }
        if(archivo.isFile) verificarExistente()
    }
    private fun personaje(): JSONObject {
        val a=Registro.atributos ?: return JSONObject().put("error","Conecta un personaje y espera sus atributos.")
        val clase=Registro.clase ?: return JSONObject().put("error","Clase no disponible.")
        val base=Registro.parametro("Nivel base") ?: return JSONObject().put("error","Nivel base no disponible.")
        val job=Registro.parametro("Nivel de clase") ?: return JSONObject().put("error","Nivel de clase no disponible.")
        val mochila=Registro.mochila.filter { it.equipado }
        if(mochila.isEmpty() || Registro.skills.isEmpty()) return JSONObject().put("error","Equipo o habilidades aún no recibidos.")
        return JSONObject().put("nombre",Registro.nombrePersonaje).put("clase",clase).put("base",base).put("job",job)
            .put("objetivo",Registro.paseObjetivo ?: 1113)
            .put("attributes",JSONObject().put("str",a.str).put("agi",a.agi).put("vit",a.vit).put("int",a.int).put("dex",a.dex).put("luk",a.luk))
            .put("equipo",JSONArray().apply { mochila.forEach { o -> put(JSONObject().put("id",o.itemId).put("refine",o.refino).put("cards",JSONArray(o.cartas)).put("cantidad",o.cantidad)) } })
            .put("skills",JSONArray().apply { Registro.skills.filter { it.nivel>0 }.forEach { h -> put(JSONObject().put("id",h.id).put("level",h.nivel)) } })
    }
    private fun comprobar(f:File):Boolean {
        if(f.length()>12_000_000 || !f.isFile) return false
        val md=MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input -> val b=ByteArray(32768); while(true) { val n=input.read(b); if(n<0)break; md.update(b,0,n) } }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 255) }==digest
    }
    private fun abrir() { estado.text="Datos 236 verificados · simulación local (sin órdenes al juego)"; web.loadUrl(raiz+"index.html") }
    private fun verificarExistente() { Thread { val ok=runCatching { comprobar(archivo) }.getOrDefault(false); runOnUiThread { if(!isFinishing && ok) abrir() } }.start() }
    @Deprecated("Activity result")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=236 || resultCode!=RESULT_OK) return
        val uri=data?.data ?: return
        importar.isEnabled=false
        estado.text="Verificando paquete…"
        Thread {
            val tmp=File(filesDir,"ro-wiki-236.tmp")
            val r=runCatching {
                contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o ->
                    val b=ByteArray(32768);var total=0
                    while(true){ val n=i.read(b);if(n<0)break;total+=n;check(total<=12_000_000){"Archivo demasiado grande"};o.write(b,0,n) }
                } }
                check(comprobar(tmp)){"El paquete no coincide con la revisión 236 verificada"}
                check(tmp.renameTo(archivo)){"No se pudo guardar el paquete"}
            }
            tmp.delete()
            runOnUiThread { if(!isFinishing) { importar.isEnabled=true; if(r.isSuccess) abrir() else estado.text=r.exceptionOrNull()?.message ?: "Error al importar" } }
        }.start()
    }
    override fun onDestroy() { try { web.destroy() } catch (e: Exception) { }; super.onDestroy() }
    // Mientras la miras, la app no se instala sola encima (v1.211).
    override fun onStart() { super.onStart(); Actualizador.pantallasVisibles++ }
    override fun onStop() { super.onStop(); Actualizador.pantallasVisibles-- }

    companion object {
        const val MOTOR_CAIDO = "La página se cerró sola (al teléfono le faltó memoria, o falló). Vuelve a abrirla."
    }
}
