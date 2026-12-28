package io.github.nuccig.hilohelper

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.opencv.android.OpenCVLoader
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.imgcodecs.Imgcodecs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

/** Os arquivos de referência que `android/preparar.py` gravou no PC. Faltou um, o teste falha. */
object Ouro {
    /** O app (modelos e referências). */
    val app: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** Quem abre o menu num teste grava isto antes: senão o guia ou as novidades abrem por cima. */
    fun guiaVisto() {
        app.getSharedPreferences("preferencias", Context.MODE_PRIVATE).edit()
            .putBoolean(GUIA_VISTO, true).putString("versao_vista", BuildConfig.VERSAO).commit()
    }

    private fun abrir(nome: String) = InstrumentationRegistry.getInstrumentation().context.assets.open(nome)

    private fun texto(nome: String) = abrir("ouro/$nome").use { it.readBytes().decodeToString() }

    val manifesto: JSONObject by lazy { JSONObject(texto("manifesto.json")) }

    /** Um grupo de casos, já com a contagem conferida contra o manifesto. */
    fun grupo(nome: String): List<JSONObject> {
        val lista = JSONArray(texto("$nome.json"))
        assertEquals("casos em $nome.json", manifesto.getJSONObject("grupos").getInt(nome), lista.length())
        check(lista.length() > 0) { "$nome.json vazio" }
        return List(lista.length()) { lista.getJSONObject(it) }
    }

    /** Todos os grupos e todas as imagens que o PC gravou. */
    fun conferirManifesto() {
        val grupos = manifesto.getJSONObject("grupos")
        for (nome in grupos.keys()) grupo(nome)
        val imagens = InstrumentationRegistry.getInstrumentation().context.assets.list("ouro/img")!!
        assertEquals("imagens em ouro/img", manifesto.getInt("imagens"), imagens.size)
        check(File(cartas, "cartas.json").isFile && File(cartas, "nomes.json").isFile) { "cards.zip sem a base" }
        val pngs = File(cartas, "assets").walk().count { it.extension == "png" }
        assertEquals("imagens em cards.zip", manifesto.getInt("cartas_imagens"), pngs)
    }

    /** PNG como o PC decodificou. BitmapFactory pré-multiplica o alfa: não serve. */
    fun imagem(nome: String): Mat {
        check(OpenCVLoader.initLocal()) { "OpenCV não carregou" }
        val bytes = MatOfByte(*abrir("ouro/img/$nome").use { it.readBytes() })
        val img = Imgcodecs.imdecode(bytes, Imgcodecs.IMREAD_UNCHANGED)
        bytes.release()
        check(!img.empty()) { "não decodificou: $nome" }
        return img
    }

    /** O pacote de cartas aberto numa pasta: cartas.json, nomes.json e assets/. */
    val cartas: File by lazy {
        val pasta = File(app.cacheDir, "cartas")
        pasta.deleteRecursively()
        ZipInputStream(abrir("cards.zip")).use { zip ->
            generateSequence { zip.nextEntry }.filterNot { it.isDirectory }.forEach { entrada ->
                val arquivo = File(pasta, entrada.name)
                check(arquivo.canonicalPath.startsWith(pasta.canonicalPath + File.separator)) { entrada.name }
                arquivo.parentFile!!.mkdirs()
                arquivo.outputStream().use { zip.copyTo(it) }
            }
        }
        pasta
    }
}
