package io.github.nuccig.hilohelper

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class RunsTest {
    private val app = Ouro.app
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private val pasta = File(app.cacheDir, "runs-teste")
    private val arq = File(pasta, "runs.csv")
    private var relogio = 100.0
    private val runs = Runs(arq) { relogio }

    @Before
    fun preparar() {
        pasta.setWritable(true)
        pasta.deleteRecursively()
        pasta.mkdirs()
        preferencias.edit().clear().commit()
        Textos.iniciar(app)
    }

    @After
    fun limpar() {
        pasta.setWritable(true)
        pasta.deleteRecursively()
        preferencias.edit().clear().commit()
        Textos.iniciar(app)
    }

    // o que `Leitor` tira das telas de `testar_placar`; o LeitorTest já prova o placar
    private fun jogo() = Leitura(sequencia = 87, pontos = 36895)
    private fun fim() = Leitura(resultado = true)
    private fun recorde(n: Int) = Leitura(resultado = true, recorde = n)

    private fun total() = runs.historico().let { h -> h.size to h.sumOf { it.pontos } }

    @Test
    fun a_run_grava_uma_vez_e_espera_o_recorde() {
        val versao = Runs.versao
        assertEquals(0 to 0, total())
        assertNull(runs.ver(fim()))
        assertNull(runs.ver(jogo()))
        assertNull("grava já, mas espera a tela mostrar o recorde", runs.ver(fim()))
        assertEquals(1 to 36895, total())
        assertEquals(versao + 1, Runs.versao)
        val f = runs.ver(recorde(219))!!
        assertEquals(listOf(87, 36895, 219, false), listOf(f.sequencia, f.pontos, f.recorde, f.novoRecorde))
        assertNull(runs.ver(recorde(219)))
        runs.ver(jogo())
        assertFalse("igualar não é recorde novo", runs.ver(recorde(87))!!.novoRecorde)
        arq.delete()
        runs.ver(jogo())
        assertTrue(runs.ver(recorde(87))!!.novoRecorde)
        assertEquals(1 to 36895, total())
        runs.ver(jogo())
        runs.ver(fim())
        val semRecorde = runs.ver(Leitura())                             // saiu da tela antes de ler o recorde
        assertEquals(87, semRecorde!!.sequencia)
    }

    @Test
    fun o_recorde_que_o_app_nao_leu_fica_nulo_e_nao_comemora() {
        runs.ver(jogo())
        runs.ver(fim())
        val f = runs.ver(Leitura())!!
        assertNull(f.recorde)
        assertFalse(f.novoRecorde)
        assertNull(runs.ver(Leitura()))
        assertEquals("uma vez só no histórico", 1 to 36895, total())
    }

    @Test
    fun a_resposta_so_explica_a_derrota_se_foi_para_a_ultima_pergunta() {
        fun pergunta(nome: String) = Leitura(ok = true, sequencia = 87, pontos = 36895, stat = "pas", nome = nome)
        val carta = Leitura(motivo = "sem_pergunta", nome = "Bale", sequencia = 87, pontos = 36895)
        runs.ver(jogo())                                                 // o PC chega aqui com o recorde das runs anteriores
        runs.ver(recorde(219))
        for ((ultima, vale) in listOf("Suazo" to true, "Nusa" to false)) {
            val c = Conselho(pronto = true, leitura = pergunta("Suazo"))
            runs.ver(c.leitura!!, c)
            runs.ver(pergunta(ultima))
            runs.ver(carta)
            val f = runs.ver(recorde(219))!!
            assertSame(carta, f.carta)
            if (vale) assertSame(c, f.resposta) else assertNull(f.resposta)
        }
    }

    private fun resposta(seq: Int, veredito: String, nome: String, pac: Int) = Conselho(
        pronto = true, veredito = veredito, lado = "ACIMA", confianca = 0.7,
        previsao = Previsao("pac", pac, 0.7, 10, 7, 3, 0, emptyMap(), emptyList(), null),
        leitura = Leitura(ok = true, sequencia = seq, pontos = 5, stat = "pac", nome = nome, stats = mapOf("pac" to pac)),
    )

    @Test
    fun certeza_pulo_risco_releitura_e_derrota() {
        for (c in listOf(
            resposta(9, "ACIMA", "X", 50), resposta(0, "ACIMA", "A", 50), resposta(1, "PULAR", "B", 80),
            resposta(1, "PULAR", "C", 70), resposta(2, "PULAR", "D", 60), resposta(2, "PULAR", "D", 60),
        )) {
            runs.ver(c.leitura!!, c)
            relogio += 7
        }
        val f = runs.ver(recorde(219))!!
        assertEquals(listOf(2, 1, 1, 1), listOf(f.sequencia, f.certezas, f.pulos, f.riscos))
        assertEquals(0.3, f.sufoco!!, 0.005)
        assertEquals("o tempo conta da primeira resposta da run", 35.0, f.segundos, 1e-9)
        assertTrue(runs.respostas.isEmpty())
        val r = runs.historico().single()
        assertEquals(listOf<Any?>(1, 1, 1, 0.3, 35.0), listOf(r.certezas, r.riscos, r.pulos, r.sufoco, r.segundos))
    }

    @Test
    fun arquivo_antigo_com_linha_estragada_ganha_as_colunas() {
        arq.writeText("quando;sequencia;pontos\n2026-12-21T23:51:20;87;36895\nlixo;x;\n")
        assertEquals(0.0, resumir(runs.historico()).tempo, 0.0)
        assertEquals(0, resumir(emptyList()).runs)
        runs.gravar(Fim(109, 51300, certezas = 106, riscos = 3, pulos = 10, sufoco = 0.42, segundos = 1026.0))
        runs.gravar(Fim(4, 50, segundos = 30.0))
        val s = resumir(runs.historico())
        assertEquals(listOf<Any?>(3, 88245L, 109, 10, 1056.0, 0.42, 2),
            listOf(s.runs, s.pontos, s.melhor, s.pulos, s.tempo, s.sufoco, s.boas))
        assertEquals(66.7, s.media, 0.05)
        assertEquals(29415L, s.porRun)
        assertNull(runs.historico()[0].pulos)
        val linhas = arq.readLines()
        assertEquals("quando;sequencia;pontos;certezas;riscos;pulos;sufoco;segundos", linhas[0])
        assertEquals("a antiga e a estragada ficam como estavam", listOf("2026-12-21T23:51:20;87;36895", "lixo;x;"), linhas.subList(1, 3))
    }

    @Test
    fun so_a_linha_estragada_fica_de_fora() {
        val cabecalho = "quando;sequencia;pontos;certezas;riscos;pulos;sufoco;segundos"
        arq.writeBytes(
            "$cabecalho\r\n2026-12-21T10:00:00;1;10;1;0;0;;5\r\n".toByteArray() +
                byteArrayOf(-1, -2, 0) + "\r\n2026-12-21T10:01:00;dois;20\r\n;3;30\r\n\r\n2026-12-21T10:03:00;4;40".toByteArray(),
        )
        assertEquals(listOf(1, 4), runs.historico().map { it.sequencia })
        assertEquals(4, runs.melhor())
        assertNull(runs.historico()[0].sufoco)
    }

    @Test
    fun sem_poder_gravar_o_resumo_aparece_mesmo_assim() {
        assertTrue(pasta.setWritable(false))
        assertTrue("a pasta ainda aceita escrita", runCatching { File(pasta, "x").createNewFile() }.exceptionOrNull() is IOException)
        val versao = Runs.versao
        runs.ver(jogo())
        runs.ver(fim())
        val f = runs.ver(recorde(219))
        assertNotNull(f)
        assertEquals(87, f!!.sequencia)
        assertTrue(runs.historico().isEmpty())
        assertEquals(versao, Runs.versao)
    }

    @Test
    fun titulo_e_frase_do_fim() {
        Textos.usar(app, "en")
        assertEquals("Run over", tituloFim(Fim(49, 0)))
        assertEquals("What a run!", tituloFim(Fim(50, 0)))
        assertEquals("Amazing run!", tituloFim(Fim(100, 0)))
        assertEquals("New record!", tituloFim(Fim(3, 0, novoRecorde = true)))
        assertEquals("Your best streak so far.", fraseFim(Fim(87, 0, recorde = 87, novoRecorde = true, sufoco = 0.3)))
        assertEquals("132 short of your record.", fraseFim(Fim(87, 0, recorde = 219, sufoco = 0.3)))
        assertEquals("Closest call: right at 30%.", fraseFim(Fim(87, 0, recorde = 87, sufoco = 0.3)))
        assertEquals("Closest call: right at 1%.", fraseFim(Fim(87, 0, sufoco = 0.001)))
        assertEquals("", fraseFim(Fim(87, 0)))
    }

    // Os valores saíram do Python: `milhar` e `duracao` de hol/painel.py, `decimal` de hol/estatisticas.py, `strftime`.
    @Test
    fun numeros_e_datas_como_no_pc_nos_5_idiomas() {
        val inteiros = listOf(0, 999, 1000, 36895, 1234567)
        val decimais = listOf(0.0, 0.25, 66.25, 0.15, 12.35, 200.0 / 3)
        val datas = listOf(LocalDateTime.of(2026, 3, 5, 7, 9), LocalDateTime.of(2026, 12, 21, 23, 51))
        val ponto = listOf("0", "999", "1.000", "36.895", "1.234.567")
        val virgula = listOf("0,0", "0,2", "66,2", "0,1", "12,3", "66,7")
        val diaMes = listOf("05/03 07:09", "21/12 23:51")
        val pc = mapOf(
            "en" to Triple(listOf("0", "999", "1,000", "36,895", "1,234,567"), listOf("0.0", "0.2", "66.2", "0.1", "12.3", "66.7"),
                listOf("03/05 07:09", "12/21 23:51")),
            "pt" to Triple(ponto, virgula, diaMes),
            "es" to Triple(ponto, virgula, diaMes),
            "de" to Triple(ponto, virgula, listOf("05.03. 07:09", "21.12. 23:51")),
            "ru" to Triple(listOf("0", "999", "1\u00a0000", "36\u00a0895", "1\u00a0234\u00a0567"), virgula,
                listOf("05.03 07:09", "21.12 23:51")),
        )
        assertEquals(Textos.IDIOMAS.keys, pc.keys)
        for ((idioma, esperado) in pc) {
            Textos.usar(app, idioma)
            assertEquals(idioma, esperado, Triple(inteiros.map(::milhar), decimais.map(::decimal), datas.map(::dataHora)))
        }
    }

    @Test
    fun duracao_como_no_pc() {
        val segundos = listOf(0.0, 2.5, 29.5, 59.4, 59.6, 60.0, 89.0, 90.0, 150.0, 1056.0, 3570.0, 3599.0, 3600.0, 445500.0)
        assertEquals(
            listOf("0 s", "2 s", "30 s", "59 s", "60 s", "1 min", "1 min", "2 min", "2 min", "18 min", "1 h 00", "1 h 00", "1 h 00", "123 h 45"),
            segundos.map(::duracao),
        )
    }
}
