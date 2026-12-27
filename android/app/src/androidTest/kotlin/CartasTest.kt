package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class CartasTest {
    private val pasta = File(Ouro.app.cacheDir, "cartas-teste")
    private val dados = File(pasta, "dados")

    @Before
    fun baseAntiga() {
        pasta.deleteRecursively()
        dados.mkdirs()
        File(dados, "cartas.json").writeText("antiga")
        Cartas.buscouEm = null                              // o processo é um só: outro teste já buscou
    }

    @After
    fun limpar() {
        pasta.deleteRecursively()
    }

    private fun info(pacote: ByteArray) = JSONObject().put("versao", "1").put(
        "sha256", MessageDigest.getInstance("SHA-256").digest(pacote).joinToString("") { "%02x".format(it) },
    )

    private fun zip(vararg arquivos: Pair<String, String>): ByteArray {
        val saida = ByteArrayOutputStream()
        ZipOutputStream(saida).use { z ->
            for ((nome, texto) in arquivos) {
                z.putNextEntry(ZipEntry(nome))
                z.write(texto.toByteArray())
            }
        }
        return saida.toByteArray()
    }

    private val bom = "cartas.json" to """{"cartas":[{}]}"""

    private fun recusa(pacote: ByteArray, info: JSONObject = info(pacote), instalar: () -> Unit = {
        Cartas.instalarCartas(pacote, info, dados)
    }) {
        assertThrows(Exception::class.java) { instalar() }
        assertEquals("antiga", File(dados, "cartas.json").readText())
        assertEquals("sobrou pasta", listOf("dados"), pasta.list()!!.toList())
    }

    @Test
    fun sha_errado() = recusa(zip(bom), info(zip(bom)).put("sha256", "0".repeat(64)))

    @Test
    fun caminho_fora_da_pasta() = recusa(zip(bom, "../fora.txt" to "x"))

    @Test
    fun zip_sem_base_ou_com_base_ilegivel() {
        recusa(zip("nomes.json" to "{}"))
        recusa(zip("cartas.json" to """{"cartas":[]}"""))
        recusa(zip("cartas.json" to "lixo"))
        recusa("não é zip".toByteArray())
    }

    @Test
    fun tamanho_absurdo() {
        val pacote = zip(bom)
        recusa(pacote) { Cartas.instalarCartas(pacote, info(pacote), dados, maximo = 4) }
    }

    @Test
    fun a_troca_que_falha_volta_atras() {
        val pacote = zip(bom)
        recusa(pacote) {
            Cartas.instalarCartas(pacote, info(pacote), dados) { de, para -> de.name != "dados.novo" && de.renameTo(para) }
        }
    }

    private fun daVersao(versao: String) = File(dados, "cards.json").writeText("""{"versao":"$versao"}""")

    /** O servidor de mentira: o `cards.json` com a `versao` e o pacote; anota o que foi pedido. */
    private fun servidor(versao: String, pedidos: MutableList<String>, pacote: ByteArray = zip(bom)): (String) -> ByteArray = {
        pedidos += it
        if (it == "cards.json") info(pacote).put("versao", versao).toString().toByteArray() else pacote
    }

    @Test
    fun versao_maior_baixa_e_igual_ou_menor_nao() {
        daVersao("2026-02-01")
        for (versao in listOf("2026-02-01", "2026-01-31")) {
            val pedidos = mutableListOf<String>()
            Cartas.atualizar(dados, servidor(versao, pedidos))
            assertEquals(listOf("cards.json"), pedidos)
            assertEquals("antiga", File(dados, "cartas.json").readText())
        }
        val pedidos = mutableListOf<String>()
        val trocas = Cartas.trocas
        var avisou = false
        Cartas.atualizar(dados, servidor("2026-02-02", pedidos)) { avisou = true }
        assertEquals(listOf("cards.json", "cards.zip"), pedidos)
        assertTrue(avisou)
        assertEquals(bom.second, File(dados, "cartas.json").readText())
        assertEquals(trocas + 1, Cartas.trocas)
    }

    @Test
    fun base_sem_cards_json_nunca_e_trocada() {
        val pedidos = mutableListOf<String>()
        Cartas.atualizar(dados, servidor("9999", pedidos))
        assertEquals(emptyList<String>(), pedidos)
        assertEquals("antiga", File(dados, "cartas.json").readText())
    }

    @Test
    fun o_intervalo_dobra_de_5_ate_300() {
        assertEquals(listOf(5L, 10L, 20L, 40L, 80L, 160L, 300L, 300L), (1..8).map(Cartas::espera))
        assertEquals(300L, Cartas.espera(1_000))
    }

    private fun ate(ja: () -> Boolean) {
        val fim = System.currentTimeMillis() + 10_000
        while (!ja()) {
            assertTrue("esperei a busca; a linha está em ${Cartas.naLinha}", System.currentTimeMillis() < fim)
            Thread.sleep(20)
        }
    }

    @Test
    fun a_busca_calada_nao_aparece_o_toque_a_mostra_e_nao_abre_outra() {
        daVersao("1")
        val solta = CountDownLatch(1)
        val pedidos = AtomicInteger()
        val preso: (String) -> ByteArray = {
            pedidos.incrementAndGet()
            solta.await(10, TimeUnit.SECONDS)
            error("sem rede")
        }
        Cartas.buscar(dados, aPedido = false, preso)
        assertEquals(null, Cartas.naLinha)
        Cartas.buscar(dados, aPedido = true, preso)
        Cartas.buscar(dados, aPedido = true, preso)
        assertEquals("procurando_cartas" to 0, Cartas.naLinha)
        solta.countDown()
        ate { Cartas.naLinha == "cartas_erro" to 0 }
        assertEquals("duas buscas", 1, pedidos.get())
    }

    @Test
    fun a_busca_diz_que_baixa_e_quantas_cartas_ha() {
        daVersao("1")
        val pacote = zip("cartas.json" to """{"cartas":[{},{},{}]}""")
        val solta = CountDownLatch(1)
        Cartas.buscar(dados, aPedido = true) { nome ->
            if (nome == "cards.json") info(pacote).put("versao", "2").toString().toByteArray()
            else pacote.also { solta.await(10, TimeUnit.SECONDS) }
        }
        ate { Cartas.naLinha == "baixando_cartas" to 0 }
        solta.countDown()
        ate { Cartas.naLinha == "cartas_ok" to 3 }
    }

    @Test
    fun a_busca_calada_espera_uma_hora_so_depois_de_dar_certo() {
        daVersao("1")
        File(dados, "cartas.json").writeText(bom.second)    // uma busca que dá certo conta as cartas
        val pedidos = AtomicInteger()
        var rede = false
        val servidor: (String) -> ByteArray = {
            pedidos.incrementAndGet()
            check(rede) { "sem rede" }
            """{"versao":"1"}""".toByteArray()
        }
        fun buscar(aPedido: Boolean) {
            Cartas.buscar(dados, aPedido, servidor)
            ate { Thread.getAllStackTraces().keys.none { it.name == "cartas" } }
        }
        buscar(aPedido = true)
        assertEquals("cartas_erro" to 0, Cartas.naLinha)
        buscar(aPedido = false)
        assertEquals("a que falhou não conta", 2, pedidos.get())
        assertEquals("a calada que roda devolve o nome à linha", null, Cartas.naLinha)
        rede = true
        buscar(aPedido = false)
        buscar(aPedido = false)
        assertEquals("repetiu dentro da hora", 3, pedidos.get())
        buscar(aPedido = true)
        assertEquals("o toque sempre busca", 4, pedidos.get())
        buscar(aPedido = false)
        assertEquals("a calada barrada não mexe na linha", "cartas_ok" to 1, Cartas.naLinha)
        Cartas.buscouEm = Cartas.buscouEm!! - 3_600_000
        buscar(aPedido = false)
        assertEquals("passada a hora", 5, pedidos.get())
    }

    /** Entre os dois renames da troca não há `cartas.json`: a demonstração espera, em vez de cair. */
    @Test
    fun a_demonstracao_espera_a_troca_da_pasta() {
        val pacote = InstrumentationRegistry.getInstrumentation().context.assets.open("cards.zip").use { it.readBytes() }
        Cartas.instalarCartas(pacote, info(pacote), dados)
        val noMeio = CountDownLatch(1)
        val solta = CountDownLatch(1)
        var troca: Result<Unit>? = null
        val instalando = thread {
            troca = runCatching {
                Cartas.instalarCartas(pacote, info(pacote), dados) { de, para ->
                    if (de.name == "dados.novo") {
                        noMeio.countDown()
                        solta.await(30, TimeUnit.SECONDS)
                    }
                    de.renameTo(para)
                }
            }
        }
        assertTrue(noMeio.await(30, TimeUnit.SECONDS))
        var lidas: Result<List<Rodada>>? = null
        val lendo = thread { lidas = runCatching { lerRodadas(dados) } }
        ate { lendo.state == Thread.State.BLOCKED || lendo.state == Thread.State.TERMINATED }
        val estado = lendo.state
        solta.countDown()
        lendo.join(60_000)
        instalando.join(60_000)
        troca!!.getOrThrow()
        assertEquals("leu no meio da troca: ${lidas?.exceptionOrNull()}", Thread.State.BLOCKED, estado)
        assertEquals(3, lidas!!.getOrThrow().size)
    }

    @Test
    fun o_pacote_bom_instala() {
        val pacote = InstrumentationRegistry.getInstrumentation().context.assets.open("cards.zip").use { it.readBytes() }
        dados.deleteRecursively()
        assertFalse(Cartas.prontas(dados))
        Cartas.instalarCartas(pacote, info(pacote), dados)
        assertTrue(Cartas.prontas(dados))
        assertTrue(JSONObject(File(dados, "cartas.json").readText()).getJSONArray("cartas").length() > 1000)
        assertEquals("1", JSONObject(File(dados, "cards.json").readText()).getString("versao"))
        assertEquals(listOf("dados"), pasta.list()!!.toList())
    }
}
