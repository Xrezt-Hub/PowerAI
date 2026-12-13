package com.power.ai

import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder

data class Source(val title: String, val url: String)

object Brain {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/130 Mobile Safari/537.36"
    private val stop = setOf("the","a","an","is","are","was","of","to","in","on","for","and","or","what","how","who","why","when","does","do","i","me","my")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun get(url: String) = Jsoup.connect(url).userAgent(UA).timeout(10000).get()

    private fun duck(q: String): List<Source> =
        get("https://html.duckduckgo.com/html/?q=" + enc(q)).select("a.result__a").mapNotNull {
            val href = it.attr("href")
            val url = if ("uddg=" in href) URLDecoder.decode(href.substringAfter("uddg=").substringBefore("&"), "UTF-8") else href
            if (url.startsWith("http") && "duckduckgo.com/y.js" !in url) Source(it.text(), url) else null
        }.take(5)

    private fun wiki(q: String): List<Source> =
        get("https://en.wikipedia.org/w/index.php?fulltext=1&search=" + enc(q))
            .select(".mw-search-result-heading a").take(3)
            .map { Source(it.text(), it.absUrl("href")) }

    fun answer(q: String): String {
        val sources = runCatching { duck(q) }.getOrDefault(emptyList())
            .ifEmpty { runCatching { wiki(q) }.getOrDefault(emptyList()) }
        if (sources.isEmpty()) return "No results. Check your internet or try other words."

        val words = q.lowercase().split(Regex("\\W+")).filter { it.length > 1 && it !in stop }.toSet()
        val found = mutableListOf<Triple<Int, String, Int>>()
        sources.forEachIndexed { i, s ->
            runCatching {
                get(s.url).select("p, li").map { it.text() }
                    .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
                    .filter { it.length in 50..300 }
                    .forEach { line ->
                        val low = line.lowercase()
                        val score = words.count { it in low }
                        if (score > 0) found.add(Triple(score, line, i + 1))
                    }
            }
        }
        val best = found.sortedByDescending { it.first }.distinctBy { it.second }.take(6)
        val text = if (best.isEmpty()) "Could not read the pages. Open the links below."
                   else best.joinToString("\n\n") { "• ${it.second} [${it.third}]" }
        val links = sources.mapIndexed { i, s -> "[${i + 1}] ${s.title}\n${s.url}" }.joinToString("\n\n")
        return "$text\n\nSOURCES\n$links"
    }
}
