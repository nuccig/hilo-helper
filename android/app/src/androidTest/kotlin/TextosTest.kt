package io.github.nuccig.hilohelper

import android.content.Context
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nuccig.hilohelper.Textos.t
import io.github.nuccig.hilohelper.Textos.tn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TextosTest {
    private val app = Ouro.app
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    @Before
    @After
    fun limpar() {
        preferencias.edit().clear().commit()
        Textos.iniciar(app)
    }

    private fun celularEm(codigo: String) =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(codigo)) })

    @Test
    fun a_variante_android_ganha_e_os_campos_sao_trocados() {
        Textos.usar(app, "en")
        assertEquals("experimental", t("selo.experimental"))            // a do PC é "Experimental"
        assertEquals("Tell me what broke", t("menu.bug"))
        assertEquals("1.5 of 3.4 MB", t("android.baixado", "a" to "1.5", "n" to "3.4"))
        assertEquals("1 possible card.", tn("frase.possiveis", 1))
        assertEquals("7 possible cards.", tn("frase.possiveis", 7))
    }

    @Test
    fun sem_escolha_vale_o_celular_ou_ingles() {
        Textos.iniciar(celularEm("pt-BR"))
        assertEquals("pt", Textos.idioma)
        Textos.iniciar(celularEm("fr-FR"))
        assertEquals("en", Textos.idioma)
        preferencias.edit().putString("idioma", "xx").commit()
        Textos.iniciar(celularEm("es-ES"))
        assertEquals("es", Textos.idioma)
    }

    @Test
    fun a_escolha_sobrevive_a_reabrir_e_avisa() {
        var avisos = 0
        val ouvinte = { avisos++; Unit }
        Textos.aoTrocar.add(ouvinte)
        try {
            Textos.usar(app, "de")
            Textos.usar(app, "xx")                                       // desconhecido: nada muda
        } finally {
            Textos.aoTrocar.remove(ouvinte)
        }
        assertEquals(1, avisos)
        assertEquals("de", preferencias.getString("idioma", null))
        Textos.iniciar(celularEm("pt-BR"))
        assertEquals("de", Textos.idioma)
    }
}
