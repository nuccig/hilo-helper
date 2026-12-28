package io.github.nuccig.hilohelper

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArraySet

/** Porte de hol/textos.py: os mesmos arquivos de hol/idiomas/, que entram como asset. */
object Textos {
    val IDIOMAS = linkedMapOf("en" to "English", "pt" to "Português", "es" to "Español", "de" to "Deutsch", "ru" to "Русский")
    private lateinit var todos: Map<String, JSONObject>
    private lateinit var doSite: Map<String, JSONObject>          // site/idiomas/, para as novidades

    /** Estado do Compose: quem leu um texto na tela é redesenhado na troca. */
    var idioma by mutableStateOf("en")
        private set

    /** Para quem não é Compose (a notificação do serviço). */
    val aoTrocar = CopyOnWriteArraySet<() -> Unit>()

    private fun preferencias(contexto: Context) = contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    /** Antes do primeiro `t`, em cada ponto de entrada (tela e serviço). Pode repetir. */
    fun iniciar(contexto: Context) {
        if (!::todos.isInitialized) {
            fun ler(nome: String) = JSONObject(contexto.assets.open(nome).use { it.readBytes().decodeToString() })
            doSite = IDIOMAS.keys.associateWith { ler("site/$it.json") }
            todos = IDIOMAS.keys.associateWith { ler("$it.json") }
        }
        val salvo = preferencias(contexto).getString("idioma", null)
        idioma = salvo?.takeIf { it in IDIOMAS } ?: detectar(contexto.resources.configuration.locales[0].language)
    }

    fun detectar(codigo: String) = codigo.take(2).lowercase().takeIf { it in IDIOMAS } ?: "en"

    fun usar(contexto: Context, novo: String) {
        if (novo !in IDIOMAS) return
        preferencias(contexto).edit().putString("idioma", novo).apply()
        idioma = novo
        aoTrocar.forEach { it() }
    }

    /** "<chave>.android" ganha de "<chave>" quando existe. */
    fun t(chave: String, vararg valores: Pair<String, Any>): String {
        val ingles = todos.getValue("en")
        val nome = if (ingles.has("$chave.android")) "$chave.android" else chave
        val texto = todos.getValue(idioma).optString(nome).ifEmpty { ingles.optString(nome, nome) }
        return valores.fold(texto) { s, (campo, valor) -> s.replace("{$campo}", valor.toString()) }
    }

    /** O que mudou na `versao`, no idioma atual: as frases do site, na ordem do arquivo. */
    fun novidades(versao: String = BuildConfig.VERSAO): List<String> {
        val prefixo = "novidades.${versao.replace(".", "")}."
        val tabela = doSite.getValue(idioma)
        return tabela.keys().asSequence().filter { it.startsWith(prefixo) }.map(tabela::getString).toList()
    }

    /** Escolhe entre "<chave>.um" e "<chave>.varios". */
    fun tn(chave: String, n: Int, vararg valores: Pair<String, Any>) =
        t("$chave.${if (n == 1) "um" else "varios"}", "n" to n, *valores)
}
