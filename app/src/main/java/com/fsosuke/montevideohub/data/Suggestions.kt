package com.fsosuke.montevideohub.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** Letzte Suchanfragen (lokal). */
object SearchHistory {
    private lateinit var prefs: SharedPreferences
    private val _items = MutableStateFlow<List<String>>(emptyList())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)
        _items.value = runCatching {
            JSONArray(prefs.getString("items", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }
        }.getOrDefault(emptyList())
    }

    fun add(query: String) = save((listOf(query) + _items.value.filter { it != query }).take(30))
    fun remove(query: String) = save(_items.value.filter { it != query })

    private fun save(list: List<String>) {
        _items.value = list
        prefs.edit().putString("items", JSONArray(list).toString()).apply()
    }
}

/** Vorschläge beim Tippen – YouTube und niconico zusammen. */
object Suggestions {
    suspend fun load(query: String): List<String> = coroutineScope {
        val yt = async { runCatching { youtube(query) }.getOrDefault(emptyList()) }
        val nico = async { runCatching { nico(query) }.getOrDefault(emptyList()) }
        val a = yt.await()
        val b = nico.await()
        buildList {
            for (i in 0 until maxOf(a.size, b.size)) {
                a.getOrNull(i)?.let(::add)
                b.getOrNull(i)?.let(::add)
            }
        }.distinctBy { it.lowercase() }.filter { !it.equals(query, ignoreCase = true) }.take(12)
    }

    private suspend fun youtube(query: String): List<String> = withContext(Dispatchers.IO) {
        val region = Settings.value.region
        val url = "https://suggestqueries.google.com/complete/search".toHttpUrl().newBuilder()
            .addQueryParameter("client", "firefox").addQueryParameter("ds", "yt")
            .addQueryParameter("hl", region.language).addQueryParameter("gl", region.country)
            .addQueryParameter("oe", "utf-8").addQueryParameter("q", query).build()
        val a = JSONArray(text(url.toString())).getJSONArray(1)
        (0 until a.length()).map { a.getString(it) }
    }

    private suspend fun nico(query: String): List<String> = withContext(Dispatchers.IO) {
        val url = "https://sug.search.nicovideo.jp/suggestion/expand".toHttpUrl().newBuilder().addPathSegment(query).build()
        val a = JSONObject(text(url.toString())).getJSONArray("candidates")
        (0 until a.length()).map { a.getString(it) }
    }

    private fun text(url: String): String =
        Http.client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            r.body?.string().orEmpty()
        }
}
