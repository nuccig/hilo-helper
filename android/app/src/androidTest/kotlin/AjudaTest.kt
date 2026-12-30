package io.github.nuccig.hilohelper

import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AjudaTest {
    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @Before
    fun semRespostas() = Tempos.limpar()                // o processo dos testes é um só

    @After
    fun voltar() {
        Tempos.limpar()
        Textos.usar(Ouro.app, anterior)
    }

    @Test
    fun com_respostas_os_detalhes_levam_os_tempos_nos_5_idiomas() {
        Tempos.mudou(2_000_000_000)
        Tempos.guardar(Medida(1_000_000_000, 3, 738, 1306), 3_460_000_000)
        Tempos.guardar(Medida(5_000_000_000, 1, 40, 0), 5_960_000_000)
        for (idioma in Textos.IDIOMAS.keys) {
            Textos.usar(Ouro.app, idioma)
            val url = Ajuda.urlIssue()
            val linhas = listOf(
                t("bug.tempo", "total" to "2.5", "leituras" to 3, "ocr" to "0.7", "dicas" to "1.3", "painel" to 1),
                t("bug.tempo", "total" to "1.0", "leituras" to 1, "ocr" to "0.0", "dicas" to "0.0", "painel" to 0),
            )
            assertTrue(linhas[0], linhas[0].startsWith("2.5 ") && '{' !in linhas[0])
            assertTrue("$idioma sem o título", t("bug.tempos") != "bug.tempos")
            assertEquals(
                t("bug.modelo").trimEnd('\n') + "\n\n" + t("bug.tempos") + linhas.joinToString("") { "\n- $it" },
                Uri.parse(url).getQueryParameter("details"),
            )
        }
    }

    @Test
    fun o_link_leva_o_formulario_do_idioma_preenchido() {
        val formularios = InstrumentationRegistry.getInstrumentation().context.assets   // .github/ISSUE_TEMPLATE
        for ((idioma, nome) in Textos.IDIOMAS) {
            Textos.usar(Ouro.app, idioma)
            val url = Uri.parse(Ajuda.urlIssue())
            assertEquals("https://github.com/${BuildConfig.REPO}/issues/new", url.toString().substringBefore('?'))
            assertEquals("bug_$idioma.yml", url.getQueryParameter("template"))
            assertEquals("[Bug] ", url.getQueryParameter("title"))
            assertEquals(BuildConfig.VERSAO, url.getQueryParameter("version"))
            assertEquals(nome, url.getQueryParameter("language"))
            assertEquals(t("bug.modelo"), url.getQueryParameter("details"))
            val os = url.getQueryParameter("os")!!
            assertTrue(os, os.startsWith("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), "))
            assertTrue(os, os.endsWith(Build.MODEL))
            val formulario = formularios.open("bug_$idioma.yml").use { it.readBytes().decodeToString() }
            for (campo in listOf("version", "os", "language", "details")) {
                assertTrue("$idioma sem o campo $campo", Regex("(?m)^\\s+id: $campo\\s*$").containsMatchIn(formulario))
            }
        }
    }
}
