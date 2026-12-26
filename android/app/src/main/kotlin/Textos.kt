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

    /** Estado do Compose: quem leu um texto na tela é redesenhado na troca. */
    var idioma by mutableStateOf("en")
        private set

    /** Para quem não é Compose (a notificação do serviço). */
    val aoTrocar = CopyOnWriteArraySet<() -> Unit>()

    private fun preferencias(contexto: Context) = contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    /** Antes do primeiro `t`, em cada ponto de entrada (tela e serviço). Pode repetir. */
    fun iniciar(contexto: Context) {
        if (!::todos.isInitialized) {
            todos = IDIOMAS.keys.associateWith { i -> JSONObject(contexto.assets.open("$i.json").use { it.readBytes().decodeToString() }) }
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

    /** Escolhe entre "<chave>.um" e "<chave>.varios". */
    fun tn(chave: String, n: Int, vararg valores: Pair<String, Any>) =
        t("$chave.${if (n == 1) "um" else "varios"}", "n" to n, *valores)
}
