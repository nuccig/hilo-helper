package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A conta do tempo de cada resposta, com as horas dadas. */
@RunWith(AndroidJUnit4::class)
class TemposTest {
    private val c = Cronometro()

    @Before
    @After
    fun limpar() = Tempos.limpar()

    private fun ms(n: Long) = n * 1_000_000

    /** Uma leitura pronta do quadro de `quadro`, capturado em `captura` (ms). */
    private fun pronta(captura: Long, recomecou: Boolean = false, pergunta: Any = "phy" to 80, ocr: Long = 700,
                       dicas: Long = 1300, quadro: Long = captura - 10, mudouEm: Long = 0) =
        c.pronta(c.ler(ms(captura), ms(quadro), ms(mudouEm)), recomecou, pergunta, ocr, dicas)

    private fun guardar(fim: Long) = Tempos.guardar(c.responder()!!, ms(fim))

    @Test
    fun uma_leitura_conta_da_captura_dela() {
        pronta(1_000, recomecou = true)
        assertEquals(Tempos.Resposta(1_500, 1, 700, 1300, 0), guardar(2_500))
    }

    @Test
    fun varias_leituras_contam_da_captura_anterior_e_guardam_os_maiores_tempos() {
        c.ler(ms(500), ms(490), 0)                              // outra tela, sem a rodada
        pronta(1_000, recomecou = true, ocr = 700, dicas = 1300)
        pronta(3_000, ocr = 900, dicas = 0)
        pronta(4_000, ocr = 400, dicas = 2)
        assertEquals(Tempos.Resposta(4_500, 3, 900, 1300, 0), guardar(5_000))
    }

    @Test
    fun a_tela_parada_antes_da_pergunta_nova_nao_entra() {
        c.ler(ms(1_000), ms(990), 0)
        c.igual(ms(2_000))
        c.igual(ms(60_000))
        pronta(60_100, recomecou = true, quadro = 60_050)
        assertEquals(950, guardar(61_000).msTotal)
    }

    @Test
    fun os_500_ms_depois_da_mudanca_do_painel_contam() {
        c.ler(ms(1_000), ms(990), 0)
        c.igual(ms(5_000))
        // o painel muda em 5 100: sem captura até 5 600, e o primeiro quadro que vale é de 5 620
        pronta(5_630, recomecou = true, quadro = 5_620, mudouEm = 5_600)
        assertEquals(1_000, guardar(6_000).msTotal)
    }

    @Test
    fun a_leitura_que_nao_ficou_pronta_no_meio_nao_conta() {
        pronta(1_000, recomecou = true, ocr = 999)
        c.igual(ms(1_500))
        c.ler(ms(2_000), ms(1_990), 0)                          // não pronta: gasta a tela parada de antes
        c.semRodada()                                           // revelando, sem_pergunta, procurando, janela_pequena
        pronta(3_000, recomecou = true, ocr = 500, dicas = 600)  // o `Firme` é novo depois dela
        assertEquals(Tempos.Resposta(2_000, 1, 500, 600, 0), guardar(4_000))
    }

    @Test
    fun a_leitura_que_falha_com_a_rodada_na_tela_conta() {
        c.falhou(c.ler(ms(1_000), ms(990), 0), 800, 1_000)      // sem_numero, sem conta antes: começa nela
        c.falhou(c.ler(ms(2_000), ms(1_990), 0))                // erro_leitura: mantém o início
        pronta(3_000, recomecou = true, ocr = 500, dicas = 600)
        assertEquals(Tempos.Resposta(3_000, 3, 800, 1_000, 0), guardar(4_000))
        c.falhou(c.ler(ms(5_000), ms(4_990), 0))                // depois da resposta: nada da conta anterior
        pronta(6_000, recomecou = true, pergunta = "def" to 40)
        assertEquals(2, guardar(7_000).leituras)
    }

    @Test
    fun um_arraste_conta_uma_mudanca() {
        val arrasto = Any()
        // começa antes do início da resposta: vale a hora de soltar
        for (hora in 600L..1_400L step 200) Tempos.mudou(ms(hora), arrasto)
        Tempos.mudou(ms(1_600), Any())                          // outro arraste
        pronta(1_000, recomecou = true)
        assertEquals(2, guardar(2_000).painel)
    }

    @Test
    fun a_tela_apagada_zera_a_conta() {
        pronta(1_000, recomecou = true)
        c.zerar()
        // o `Firme` não recomeçou, e o quadro guardado é o de antes de apagar
        pronta(60_000, quadro = 900)
        assertEquals(Tempos.Resposta(1_000, 1, 700, 1300, 0), guardar(61_000))
    }

    @Test
    fun a_releitura_por_prazo_conta_da_leitura_anterior() {
        c.ler(ms(1_000), ms(990), 0)
        c.igual(ms(1_400))
        val inicio = c.ler(ms(1_500), ms(1_490), 0, porPrazo = true)
        c.pronta(inicio, true, "phy" to 80, 700, 1300)
        assertEquals(1_000, guardar(2_000).msTotal)
    }

    @Test
    fun so_as_mudancas_do_painel_dentro_do_intervalo_contam() {
        for (hora in listOf(900L, 1_000L, 1_700L, 2_600L)) Tempos.mudou(ms(hora))
        pronta(1_000, recomecou = true)
        assertEquals(2, guardar(2_500).painel)
    }

    @Test
    fun a_resposta_descartada_nao_e_guardada() {
        pronta(1_000, recomecou = true)
        c.responder()                                           // `naTela` não chama `guardar`
        assertEquals(emptyList<Tempos.Resposta>(), Tempos.ultimas)
    }

    @Test
    fun so_a_primeira_resposta_da_pergunta_conta() {
        pronta(1_000, recomecou = true)
        guardar(2_000)
        pronta(3_000, recomecou = true)                         // dicas novas na mesma pergunta
        pronta(4_000)
        assertNull(c.responder())
        pronta(5_000, recomecou = true, pergunta = "def" to 40)
        assertEquals(1, guardar(6_000).leituras)
        c.outraRodada()
        pronta(7_000, recomecou = true, pergunta = "def" to 40)
        assertEquals(1, guardar(8_000).leituras)
    }

    @Test
    fun a_pergunta_respondida_nao_volta_depois_de_recarregar_as_cartas() {
        pronta(1_000, recomecou = true)
        guardar(2_000)
        // o serviço não chama `outraRodada` na recarga; o `Firme` é novo e recomeça
        pronta(9_000, recomecou = true)
        assertNull(c.responder())
    }

    @Test
    fun ficam_as_5_ultimas() {
        for (n in 1..6) Tempos.guardar(Medida(0, n), ms(1_000))
        assertEquals(listOf(2, 3, 4, 5, 6), Tempos.ultimas.map { it.leituras })
    }
}
