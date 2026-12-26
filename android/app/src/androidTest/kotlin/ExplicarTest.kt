package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Cada ramo de `explicar`. As frases são a saída de hol/painel.py `explicar`, em inglês, para os mesmos casos. */
@RunWith(AndroidJUnit4::class)
class ExplicarTest {
    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @After
    fun voltar() = Textos.usar(Ouro.app, anterior)

    private fun caso(
        veredito: String, lado: String, n: Int, acima: Int, certeza: Boolean = false, dicas: Boolean = true,
        unica: Pair<String, Int>? = null, pulos: Int? = null, stat: String = "ovr",
    ) = Conselho(
        pronto = true, veredito = veredito, lado = lado, certeza = certeza, leitura = Leitura(pulos = pulos),
        previsao = Previsao(stat, 80, 0.6, n, acima, n - acima, 0, if (dicas) mapOf("liga" to 13) else emptyMap(), emptyList(), unica),
    )

    @Test
    fun cada_ramo_como_no_pc() {
        Textos.usar(Ouro.app, "en")
        val casos = listOf(
            caso("ACIMA", "ACIMA", 1, 1, unica = "Valmor" to 91, stat = "pac") to "It can only be Valmor, with 91 PAC.",
            caso("ACIMA", "ACIMA", 37, 37, certeza = true) to "All 37 possible cards are higher.",
            caso("ABAIXO", "ABAIXO", 21, 0, certeza = true) to "All 21 possible cards are lower.",
            caso("ACIMA", "ACIMA", 5, 5) to "The 5 cards I found are higher.",
            caso("ABAIXO", "ABAIXO", 1, 0) to "The one card I found is lower.",
            caso("PULAR", "ACIMA", 900, 500, dicas = false, pulos = 2) to
                "A guess from the average of all cards.\nUse a skip: you have 2.",
            caso("PULAR", "ABAIXO", 4, 0, pulos = 1) to "The 4 cards I found are lower.\nUse your last skip.",
            caso("PULAR", "ACIMA", 1, 1, pulos = 1) to "The one card I found is higher.\nUse your last skip.",
            caso("PULAR", "ACIMA", 37, 23, pulos = 2) to "23 of 37 possible cards are higher.\nUse a skip: you have 2.",
            caso("PULAR", "ABAIXO", 10, 2) to "8 of 10 possible cards are lower.\nNo skips left? Lower.",
            caso("PULAR", "ACIMA", 9, 3, pulos = 0) to "9 possible cards.\nNo skips: risk Higher.",
            caso("PULAR", "ACIMA", 1, 0, pulos = 0) to "1 possible card.\nNo skips: risk Higher.",
        )
        assertEquals(casos.map { it.second }, casos.map { explicar(it.first) })
    }
}
