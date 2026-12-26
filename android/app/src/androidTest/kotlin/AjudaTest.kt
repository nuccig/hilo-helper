package io.github.nuccig.hilohelper

import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AjudaTest {
    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @After
    fun voltar() = Textos.usar(Ouro.app, anterior)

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
