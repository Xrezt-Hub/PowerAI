package com.power.ai

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.util.Linkify
import android.widget.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getPreferences(MODE_PRIVATE)

        fun field(h: String, key: String? = null) = EditText(this).apply {
            hint = h
            isSingleLine = true
            if (key != null) setText(prefs.getString(key, ""))
        }
        val query = field("Ask anything…")
        val server = field("MCP server URL (optional)", "url")
        val tool = field("MCP tool name (blank = list tools)", "tool")
        val output = TextView(this).apply {
            textSize = 16f
            setTextIsSelectable(true)
        }
        val ask = Button(this).apply { text = "Search" }
        val google = Button(this).apply { text = "Open in Google" }

        ask.setOnClickListener {
            val q = query.text.toString().trim()
            val u = server.text.toString().trim()
            val t = tool.text.toString().trim()
            if (q.isEmpty()) return@setOnClickListener
            prefs.edit().putString("url", u).putString("tool", t).apply()
            ask.isEnabled = false
            output.text = "Searching…"
            thread {
                var result = runCatching { Brain.answer(q) }.getOrElse { "Search error: ${it.message}" }
                if (u.isNotEmpty()) {
                    val extra = runCatching {
                        if (t.isEmpty()) "Tools:\n" + Mcp(u).tools() else Mcp(u).call(t, q)
                    }.getOrElse { "MCP error: ${it.message}" }
                    result = "MCP\n$extra\n\nWEB\n$result"
                }
                runOnUiThread {
                    output.text = result
                    Linkify.addLinks(output, Linkify.WEB_URLS)
                    ask.isEnabled = true
                }
            }
        }
        google.setOnClickListener {
            val url = "https://www.google.com/search?q=" + Uri.encode(query.text.toString())
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            listOf(query, ask, google, server, tool, output).forEach { addView(it) }
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(box)
        })
    }
}
