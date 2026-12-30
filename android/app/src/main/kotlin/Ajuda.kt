package io.github.nuccig.hilohelper

import android.net.Uri
import android.os.Build
import io.github.nuccig.hilohelper.Textos.t
import java.util.Locale

/** Os links de ajuda de hol/rede.py. */
object Ajuda {
    fun sistema() = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"

    /** Issue nova já preenchida. Os nomes dos campos são os ids de .github/ISSUE_TEMPLATE/bug_*.yml. */
    fun urlIssue() = "https://github.com/${BuildConfig.REPO}/issues/new?" + listOf(
        "template" to "bug_${Textos.idioma}.yml", "title" to "[Bug] ", "version" to BuildConfig.VERSAO, "os" to sistema(),
        "language" to Textos.IDIOMAS.getValue(Textos.idioma), "details" to detalhes(),
    ).joinToString("&") { (campo, valor) -> "$campo=${Uri.encode(valor)}" }

    /** Como `_detalhes` de hol/rede.py: o modelo e, havendo respostas, os tempos delas. */
    private fun detalhes(): String {
        val respostas = Tempos.ultimas
        if (respostas.isEmpty()) return t("bug.modelo")
        fun s(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0)
        return t("bug.modelo").trimEnd('\n') + "\n\n" + t("bug.tempos") + respostas.joinToString("") {
            "\n- " + t("bug.tempo", "total" to s(it.msTotal), "leituras" to it.leituras, "ocr" to s(it.msOcr),
                "dicas" to s(it.msDicas), "painel" to it.painel)
        }
    }
}
