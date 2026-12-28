package io.github.nuccig.hilohelper

import android.app.Activity
import android.app.Instrumentation
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Programa.Estado
import io.github.nuccig.hilohelper.Programa.Fase
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val INSTALADA = "1.4.0"
private const val ENDERECO = "https://exemplo.invalid/HiLo-Helper.apk"

@RunWith(AndroidJUnit4::class)
class ProgramaTest {
    private val pasta = File(Ouro.app.cacheDir, "programa-teste")
    private val apk = ByteArray(200_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }

    private val pedidos = mutableListOf<String>()           // endereços pedidos ao servidor de mentira
    private val abertos = mutableListOf<File>()             // o que chegou ao instalador

    @Before
    fun vazio() {
        pasta.deleteRecursively()
        Programa.esquecer()                                  // o processo é um só
    }

    @After
    fun limpar() {
        ate { parado() }
        pasta.deleteRecursively()
        Programa.esquecer()
    }

    private fun release(tag: String = "v1.5.0", nome: String = "HiLo-Helper.apk", digest: String? = "sha256:$sha") =
        JSONObject().put("tag_name", tag).put(
            "assets",
            JSONArray().put(JSONObject().put("name", "HiLo-Helper-Setup.exe")).put(
                JSONObject().put("name", nome).put("browser_download_url", ENDERECO).put("digest", digest ?: JSONObject.NULL),
            ),
        )

    private fun servidor(
        release: String = release().toString(),
        baixar: (OutputStream) -> Unit = { it.write(apk) },
    ): Servidor = { url, para, progresso ->
        synchronized(pedidos) { pedidos += url }
        if (url == ENDERECO) {
            baixar(para)
            progresso(apk.size.toLong(), apk.size.toLong())
        } else para.write(release.toByteArray())
    }

    private fun parado() = Thread.getAllStackTraces().keys.none { it.name in listOf("programa", "atualizacao", "retomada") }

    private fun ate(ja: () -> Boolean) {
        val fim = System.currentTimeMillis() + 10_000
        while (!ja()) {
            assertTrue("esperei; a linha está em ${Programa.naLinha}", System.currentTimeMillis() < fim)
            Thread.sleep(20)
        }
    }

    /** `instalar` é o menu na frente; nulo, o menu fora dela. */
    private fun tocar(servidor: Servidor, instalar: ((File) -> Unit)? = { abertos += it }) {
        Programa.naFrente(instalar)
        Programa.tocar(pasta, INSTALADA, servidor)
        ate { parado() }
    }

    private fun buscar(aPedido: Boolean, servidor: Servidor) {
        Programa.buscar(aPedido, INSTALADA, servidor)
        ate { parado() }
    }

    private fun arquivos() = pasta.list()?.sorted() ?: emptyList()

    @Test
    fun so_a_versao_maior_com_apk_e_nova() {
        fun novo(tag: String, instalada: String = INSTALADA) = Programa.novo(release(tag), instalada)?.versao
        assertEquals("1.4.1", novo("v1.4.1"))
        assertEquals("1.10.0", novo("v1.10.0", "1.9.0"))
        assertEquals("2.0.0", novo("v2.0.0", "1.99.99"))
        assertNull(novo("v1.4.0"))
        assertNull(novo("v1.3.9"))
        assertNull(novo("v1.9.0", "1.10.0"))
        assertNull(Programa.novo(release(nome = "HiLo-Helper-macOS.zip"), INSTALADA))
        assertNull(Programa.novo(JSONObject().put("tag_name", "v9.0.0"), INSTALADA))
        assertEquals(Programa.Nova("1.5.0", ENDERECO, sha), Programa.novo(release(), INSTALADA))
        assertEquals("o texto da tag não vira nome de arquivo", "1.5.0", novo("v1.5.0/../../x"))
    }

    @Test
    fun o_toque_diz_o_resultado_da_busca() {
        tocar(servidor(release("v1.4.0").toString()))
        assertEquals(Estado(Fase.EM_DIA), Programa.naLinha)
        tocar(servidor("lixo"))
        assertEquals(Estado(Fase.SEM_INTERNET), Programa.naLinha)
        tocar(servidor())
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
        assertEquals("procurar não baixa", emptyList<String>(), arquivos())
    }

    @Test
    fun a_calada_so_mostra_versao_nova_e_espera_uma_hora() {
        buscar(aPedido = false, servidor("lixo"))
        assertNull(Programa.naLinha)
        buscar(aPedido = false, servidor(release("v1.4.0").toString()))
        assertNull(Programa.naLinha)
        buscar(aPedido = false, servidor())
        assertEquals("repetiu dentro da hora", 2, pedidos.size)
        Programa.buscouEm = Programa.buscouEm!! - 3_600_000
        buscar(aPedido = false, servidor())
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
        Programa.buscouEm = null
        buscar(aPedido = false, servidor("lixo"))
        assertEquals("a calada que falha não tira a oferta", Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
    }

    @Test
    fun o_toque_durante_a_calada_a_mostra_e_nao_abre_outra() {
        val solta = CountDownLatch(1)
        val preso: Servidor = { url, _, _ ->
            synchronized(pedidos) { pedidos += url }
            solta.await(10, TimeUnit.SECONDS)
            throw IOException("sem rede")
        }
        Programa.buscar(aPedido = false, INSTALADA, preso)
        assertNull(Programa.naLinha)
        repeat(2) { Programa.tocar(pasta, INSTALADA, preso) }
        assertEquals(Estado(Fase.PROCURANDO), Programa.naLinha)
        solta.countDown()
        ate { parado() }
        assertEquals(Estado(Fase.SEM_INTERNET), Programa.naLinha)
        assertEquals(1, pedidos.size)
    }

    private fun falha(servidor: Servidor) {
        Programa.esquecer()
        abertos.clear()
        tocar(servidor)                                       // procura
        tocar(servidor)                                       // baixa
        assertEquals(Estado(Fase.FALHOU, "1.5.0"), Programa.naLinha)
        assertEquals("sobrou arquivo", emptyList<String>(), arquivos())
        assertEquals("abriu o instalador", emptyList<File>(), abertos)
    }

    @Test
    fun o_que_nao_confere_nao_fica_nem_abre_o_instalador() {
        falha(servidor { it.write(apk, 0, apk.size - 1) })                   // fim cedo, sem erro
        falha(servidor { it.write(ByteArray(apk.size)) })                    // sha256 errado
        falha(servidor { it.write(apk, 0, 1000); throw IOException("conexão caiu") })
        // e dá para tentar de novo
        tocar(servidor())
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
        assertEquals(1, abertos.size)
    }

    @Test
    fun sem_digest_valido_nao_se_baixa() {
        for (digest in listOf(null, "", "sha256:abc", "sha512:" + "0".repeat(128))) {
            pedidos.clear()
            falha(servidor(release(digest = digest).toString()))
            assertTrue("$digest: pediu o arquivo", ENDERECO !in pedidos)
        }
    }

    /* Encher o disco de verdade não dá (o SELinux nega `/dev/full`): o arquivo aceita um começo e recusa o resto. */
    @Test
    fun disco_sem_espaco() {
        val cheio = { arquivo: File ->
            object : FilterOutputStream(arquivo.outputStream()) {
                var cabe = 1000
                override fun write(b: ByteArray, de: Int, n: Int) {
                    out.write(b, de, minOf(n, cabe))
                    cabe -= n
                    if (cabe < 0) throw IOException("write failed: ENOSPC (No space left on device)")
                }
            }
        }
        val erro = assertThrows(IOException::class.java) {
            Programa.baixar(Programa.novo(release(), INSTALADA)!!, pasta, servidor(), cheio)
        }
        assertTrue("$erro", "ENOSPC" in erro.message!!)
        assertEquals("sobrou arquivo", emptyList<String>(), arquivos())
    }

    @Test
    fun o_pronto_nao_baixa_de_novo_e_o_estragado_baixa() {
        tocar(servidor())
        tocar(servidor())
        assertEquals(listOf("HiLo-Helper-1.5.0.apk"), arquivos())
        fun baixados() = pedidos.count { it == ENDERECO }
        tocar(servidor())                                     // cancelou o instalador: abre outra vez
        assertEquals(1, baixados())
        assertEquals(2, abertos.size)
        abertos.last().writeText("estragado")
        tocar(servidor())
        assertEquals(2, baixados())
        assertTrue(abertos.last().readBytes().contentEquals(apk))
    }

    @Test
    fun toque_repetido_faz_um_download_so() {
        tocar(servidor())
        val solta = CountDownLatch(1)
        val preso = servidor { solta.await(10, TimeUnit.SECONDS); it.write(apk) }
        repeat(3) { Programa.tocar(pasta, INSTALADA, preso) }
        assertEquals(Estado(Fase.BAIXANDO, "1.5.0"), Programa.naLinha)
        Programa.buscouEm = null
        Programa.buscar(aPedido = false, INSTALADA, preso)     // a calada não passa por cima do download
        ate { synchronized(pedidos) { ENDERECO in pedidos } }
        Programa.limpar(pasta, INSTALADA)                      // nem a limpeza apaga o que está chegando
        assertEquals(listOf("HiLo-Helper-1.5.0.apk.parte"), arquivos())
        solta.countDown()
        ate { parado() }
        assertEquals(1, pedidos.count { it == ENDERECO })
        assertEquals(2, pedidos.size)
        assertEquals(1, abertos.size)
    }

    @Test
    fun a_limpeza_apaga_o_velho_e_guarda_o_novo() {
        pasta.mkdirs()
        listOf("1.3.0.apk", "1.4.0.apk", "1.10.0.apk", "1.5.0.apk.parte").forEach { File(pasta, "HiLo-Helper-$it").writeText("x") }
        Programa.limpar(pasta, INSTALADA)
        assertEquals(listOf("HiLo-Helper-1.10.0.apk"), arquivos())
    }

    @Test
    fun sem_app_que_abra_o_arquivo_a_linha_diz_que_falhou() {
        tocar(servidor())
        tocar(servidor()) { throw ActivityNotFoundException() }
        assertEquals(Estado(Fase.FALHOU, "1.5.0"), Programa.naLinha)
    }

    @Test
    fun fora_da_frente_o_instalador_espera_a_volta_ao_menu() {
        tocar(servidor())                                     // procura
        val menu: (File) -> Unit = { abertos += it }
        val solta = CountDownLatch(1)
        Programa.naFrente(menu)
        Programa.tocar(pasta, INSTALADA, servidor { solta.await(10, TimeUnit.SECONDS); it.write(apk) })
        Programa.naFrente(null)                               // saiu do app com o download no meio
        solta.countDown()
        ate { parado() }
        assertEquals("abriu por cima", emptyList<File>(), abertos)
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
        Programa.naFrente(menu)
        assertEquals(listOf("HiLo-Helper-1.5.0.apk"), abertos.map { it.name })
        Programa.naFrente(null)                               // o instalador pausa o menu; fechá-lo o retoma
        Programa.naFrente(menu)
        assertEquals("abriu de novo sozinho", 1, abertos.size)
        assertEquals("baixou de novo", 1, pedidos.count { it == ENDERECO })
    }

    @Test
    fun instalar_que_lanca_na_volta_diz_que_falhou() {
        tocar(servidor())
        tocar(servidor(), null)
        Programa.naFrente { throw ActivityNotFoundException() }
        assertEquals(Estado(Fase.FALHOU, "1.5.0"), Programa.naLinha)
    }

    @Test
    fun segura_a_rede_do_toque_ao_fim_do_download() {
        val segurou = mutableListOf<Boolean>()
        fun baixar(servidor: Servidor) {
            Programa.tocar(pasta, INSTALADA, servidor) { segurou += it }
            ate { parado() }
        }
        baixar(servidor())                                    // procurar não segura nada
        assertEquals(emptyList<Boolean>(), segurou)
        var noDownload = emptyList<Boolean>()
        baixar(servidor { noDownload = segurou.toList(); throw IOException("conexão caiu") })
        assertEquals(listOf(true), noDownload)
        assertEquals(listOf(true, false), segurou)
        segurou.clear()
        baixar(servidor())
        assertEquals(listOf(true, false), segurou)
    }

    /** Download que termina fora do menu, e o processo morre: só o disco fica. */
    private fun morreu_na_espera() {
        Programa.esquecer()
        tocar(servidor())
        tocar(servidor(), null)
        Programa.esquecer()
        pedidos.clear()
    }

    /** Como em `chegarAoMenu`: a limpeza e depois a retomada. */
    private fun chegar(instalada: String = INSTALADA) {
        Programa.naFrente { abertos += it }
        Programa.limpar(pasta, instalada)
        Programa.retomar(pasta, instalada)
        ate { parado() }
    }

    @Test
    fun num_processo_novo_o_que_esperava_abre_uma_vez_sem_rede() {
        morreu_na_espera()
        chegar()
        assertEquals(listOf("HiLo-Helper-1.5.0.apk"), abertos.map { it.name })
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
        assertEquals("usou a rede", emptyList<String>(), pedidos)
        chegar()
        assertEquals("abriu de novo", 1, abertos.size)
        tocar(servidor())                                     // cancelou o instalador e tocou na linha
        assertEquals(2, abertos.size)
        assertEquals("baixou de novo", emptyList<String>(), pedidos)
    }

    @Test
    fun a_retomada_nao_abre_o_que_nao_vale_e_esquece_dele() {
        val apkPronto = File(pasta, "HiLo-Helper-1.5.0.apk")
        fun nada(oQue: String, estragar: () -> Unit, instalada: String = INSTALADA) {
            abertos.clear()
            morreu_na_espera()
            estragar()
            chegar(instalada)
            assertEquals("$oQue: abriu", emptyList<File>(), abertos)
            assertNull("$oQue: a linha", Programa.naLinha)
            assertTrue("$oQue: sobrou ${arquivos()}", arquivos().all { it.endsWith(".apk") })
        }
        nada("estragado", { apkPronto.writeText("estragado") })
        nada("ausente", { apkPronto.delete() })
        nada("já instalado", {}, "1.5.0")
        nada("ilegível", { pasta.listFiles()!!.single { it != apkPronto }.writeText("lixo") })
    }

    @Test
    fun o_apk_que_some_na_espera_diz_que_falhou_sem_chamar_o_instalador() {
        tocar(servidor())
        tocar(servidor(), null)
        assertTrue(File(pasta, "HiLo-Helper-1.5.0.apk").delete())   // o Android limpou o cache
        Programa.naFrente { abertos += it }
        assertEquals(Estado(Fase.FALHOU, "1.5.0"), Programa.naLinha)
        assertEquals(emptyList<File>(), abertos)
    }

    @Test
    fun a_busca_pedida_sem_internet_nao_tira_a_oferta_da_retomada() {
        morreu_na_espera()
        val solta = CountDownLatch(1)
        Programa.buscar(aPedido = true, INSTALADA) { _, _, _ ->
            solta.await(10, TimeUnit.SECONDS)
            throw IOException("sem rede")
        }
        Programa.retomar(pasta, INSTALADA)
        ate { Programa.naLinha?.fase == Fase.NOVA }
        solta.countDown()
        ate { parado() }
        assertEquals(Estado(Fase.NOVA, "1.5.0"), Programa.naLinha)
    }

    /** O `FileProvider` de verdade: o pedido que o instalador recebe, sem abri-lo. */
    @Test
    fun o_instalador_recebe_o_arquivo_pelo_file_provider() {
        val versoes = Programa.pasta(Ouro.app).apply { mkdirs() }
        val arquivo = File(versoes, "HiLo-Helper-9.9.9.apk").apply { writeBytes(apk) }
        val fora = File(Ouro.app.cacheDir, "fora.apk")
        var pedido: Intent? = null
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent) =
                if (intent.action != Intent.ACTION_VIEW) null
                else Instrumentation.ActivityResult(Activity.RESULT_OK, null).also { pedido = intent }
        }
        val instrumentacao = InstrumentationRegistry.getInstrumentation()
        instrumentacao.addMonitor(monitor)
        try {
            Programa.instalar(Ouro.app, arquivo)
            assertNotNull(pedido)
            assertEquals("application/vnd.android.package-archive", pedido!!.type)
            assertEquals("content://${Ouro.app.packageName}.arquivos/versoes/${arquivo.name}", pedido!!.dataString)
            assertTrue(pedido!!.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertTrue(Ouro.app.contentResolver.openInputStream(pedido!!.data!!)!!.use { it.readBytes() }.contentEquals(apk))
            assertThrows(IllegalArgumentException::class.java) { Programa.instalar(Ouro.app, fora.apply { writeText("x") }) }
        } finally {
            instrumentacao.removeMonitor(monitor)
            arquivo.delete()
            fora.delete()
        }
    }
}
