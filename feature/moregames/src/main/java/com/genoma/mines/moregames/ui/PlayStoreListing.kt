package com.genoma.mines.moregames.ui

import android.net.Uri
import java.io.IOException
import org.jsoup.Jsoup

internal data class PlayStoreListing(val name: String, val iconUrl: String?)

internal fun canonicalPlayStoreUrl(value: String): String? {
    val uri = Uri.parse(value)
    if (uri.scheme != "https" || uri.encodedAuthority != "play.google.com" ||
        uri.encodedPath != "/store/apps/details"
    ) return null

    val packageName = uri.getQueryParameter("id") ?: return null
    if (!packageName.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) return null
    return "https://play.google.com/store/apps/details?id=$packageName"
}

internal fun fetchPlayStoreListing(url: String): PlayStoreListing? = try {
    val page = Jsoup.connect(url)
        .timeout(8_000)
        .maxBodySize(2_000_000)
        .followRedirects(false)
        .get()
    val name = page.selectFirst("meta[property=og:title]")?.attr("content")
        ?.removeSuffix(" - Apps on Google Play")?.trim().orEmpty()
    val icon = page.selectFirst("meta[property=og:image]")?.attr("content")
        ?.takeIf { Uri.parse(it).scheme == "https" }
    if (name.isBlank()) null else PlayStoreListing(name, icon)
} catch (_: IOException) {
    null
}
