package io.github.nuccig.hilohelper

import android.net.Uri
import android.os.Build
import io.github.nuccig.hilohelper.Textos.t

/** Os links de ajuda de hol/rede.py. */
object Ajuda {
    fun sistema() = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"

    /** Issue nova já preenchida. Os nomes dos campos são os ids de .github/ISSUE_TEMPLATE/bug_*.yml. */
    fun urlIssue() = "https://github.com/${BuildConfig.REPO}/issues/new?" + listOf(
        "template" to "bug_${Textos.idioma}.yml", "title" to "[Bug] ", "version" to BuildConfig.VERSAO, "os" to sistema(),
        "language" to Textos.IDIOMAS.getValue(Textos.idioma), "details" to t("bug.modelo"),
    ).joinToString("&") { (campo, valor) -> "$campo=${Uri.encode(valor)}" }
}
