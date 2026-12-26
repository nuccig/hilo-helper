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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class CartasTest {
    private val pasta = File(Ouro.app.cacheDir, "cartas-teste")
    private val dados = File(pasta, "dados")

    @Before
    fun baseAntiga() {
        pasta.deleteRecursively()
        dados.mkdirs()
        File(dados, "cartas.json").writeText("antiga")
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
