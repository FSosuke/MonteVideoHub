package com.fsosuke.montevideohub.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** YouTube Shorts über die Web-Schnittstelle (der Extraktor kennt Shorts in der Suche nicht). */
object YouTubeShorts {
    private const val CLIENT_VERSION = "2.20251201.01.00"

    /** Protobuf-Parameter für den „Shorts“-Reiter eines Kanals. */
    private const val CHANNEL_SHORTS = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D"

    class Page(val items: List<Track>, val continuation: String?)

    suspend fun search(query: String, continuation: String? = null): Page {
        val q = if (query.contains("#shorts")) query else "$query #shorts"
        return request("search", if (continuation != null) JSONObject().put("continuation", continuation) else JSONObject().put("query", q))
    }

    suspend fun channel(channelId: String, name: String = "", avatar: String? = null, continuation: String? = null): Page {
        val page = request(
            "browse",
            if (continuation != null) JSONObject().put("continuation", continuation)
            else JSONObject().put("browseId", channelId).put("params", CHANNEL_SHORTS),
        )
        return Page(page.items.map { it.copy(artist = name, channelId = channelId, channelAvatar = avatar) }, page.continuation)
    }

    private suspend fun request(endpoint: String, body: JSONObject): Page = withContext(Dispatchers.IO) {
        val region = Settings.value.region
        body.put(
            "context",
            JSONObject().put(
                "client",
                JSONObject()
                    .put("clientName", "WEB")
                    .put("clientVersion", CLIENT_VERSION)
                    .put("hl", region.language)
                    .put("gl", region.country)
            )
        )
        val json = Http.json(
            Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
                .header("Origin", "https://www.youtube.com")
                .header("X-YouTube-Client-Name", "1")
                .header("X-YouTube-Client-Version", CLIENT_VERSION)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
        )
        parse(json)
    }

    fun parse(json: JSONObject): Page {
        val items = mutableListOf<Track>()
        var continuation: String? = null
        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    node.optJSONObject("shortsLockupViewModel")?.let { s -> toTrack(s)?.let(items::add) }
                    // Nur der Nachlade-Eintrag der Liste zählt; Filter-Chips haben eigene Token
                    node.optJSONObject("continuationItemRenderer")?.let { c -> findToken(c)?.let { continuation = it } }
                    node.keys().forEach { walk(node.opt(it)) }
                }
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i))
            }
        }
        walk(json)
        return Page(items.distinctBy { it.id }, continuation)
    }

    private fun findToken(node: Any?): String? = when (node) {
        is JSONObject -> node.optJSONObject("continuationCommand")?.optString("token")?.takeIf { it.isNotBlank() }
            ?: node.keys().asSequence().firstNotNullOfOrNull { findToken(node.opt(it)) }
        is JSONArray -> (0 until node.length()).firstNotNullOfOrNull { findToken(node.opt(it)) }
        else -> null
    }

    /** Aufrufe stehen je nach Ausspielung in „secondaryText“ oder „secondRow“ („671万回視聴 · 1 年前“). */
    private fun viewsText(meta: JSONObject?): String =
        meta?.optJSONObject("secondaryText")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: meta?.optJSONObject("secondRow")?.optJSONArray("metadataParts")?.optJSONObject(0)
                ?.optJSONObject("text")?.optString("content").orEmpty()

    private fun toTrack(s: JSONObject): Track? {
        val id = s.optJSONObject("onTap")?.optJSONObject("innertubeCommand")
            ?.optJSONObject("reelWatchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() } ?: return null
        val meta = s.optJSONObject("overlayMetadata")
        return Track(
            source = Source.YOUTUBE,
            id = id,
            title = meta?.optJSONObject("primaryText")?.optString("content").orEmpty(),
            artist = "",
            durationSec = -1,
            // 9:16-Vorschaubild
            thumbnail = "https://i.ytimg.com/vi/$id/oardefault.jpg",
            views = parseViews(viewsText(meta)),
            isShort = true,
        )
    }

    /** „1.2万 回視聴“, „510 回視聴“, „1,2 Mio. Aufrufe“, „3.4K views“ → Zahl; -1 wenn unklar. */
    fun parseViews(text: String): Long {
        val m = Regex("""([\d.,]+)\s*(億|万|千|Mrd|Mio|Tsd|[KMB])?""").find(text) ?: return -1
        val unit = m.groupValues[2]
        val raw = m.groupValues[1].trim('.', ',')
        val number = when {
            unit.isEmpty() -> raw.replace(".", "").replace(",", "").toDoubleOrNull()
            else -> raw.replace(',', '.').toDoubleOrNull()
        } ?: return -1
        val factor = when (unit) {
            "億" -> 1e8; "万" -> 1e4; "千", "K", "Tsd" -> 1e3; "M", "Mio" -> 1e6; "B", "Mrd" -> 1e9
            else -> 1.0
        }
        return (number * factor).toLong()
    }
}

/** Themen-Reiter im Shorts-Bereich. */
enum class ShortsTopic(val query: String?) {
    FOR_YOU(null), FOLLOWING(null), NICONICO(null), VOCALOID("ボカロ"), UTATTEMITA("歌ってみた"), ANIME("アニメ"), GAME("ゲーム実況"),
}

/**
 * Endloser Shorts-Feed. „Für dich“ wird nur auf dem Gerät aus Abos, Verlauf und „いいね“ gemischt –
 * YouTube-Shorts und kurze niconico-Clips (bis 60 s) abwechselnd.
 */
class ShortsFeed(private val topic: ShortsTopic) {
    private val seen = HashSet<String>()
    private val pagers: MutableList<TrackPager> = buildPagers().toMutableList()

    private fun youtube(query: String): TrackPager {
        var continuation: String? = null
        return TrackPager { page ->
            if (page > 1 && continuation == null) return@TrackPager emptyList()
            YouTubeShorts.search(query, continuation).also { continuation = it.continuation }.items
        }
    }

    private fun channel(sub: Subscription): TrackPager {
        var continuation: String? = null
        return TrackPager { page ->
            if (page > 1 && continuation == null) return@TrackPager emptyList()
            YouTubeShorts.channel(sub.id, sub.name, sub.avatar, continuation).also { continuation = it.continuation }.items
        }
    }

    private fun nico(tag: String) = TrackPager { page ->
        NicoSource.query(tag = tag, page = page, maxDurationSec = 60).map { it.copy(isShort = true) }
    }

    private fun buildPagers(): List<TrackPager> = when (topic) {
        ShortsTopic.FOR_YOU -> {
            val artists = Taste.topArtists(3)
            val subs = SubscriptionStore.items.value.filter { it.source == Source.YOUTUBE }.shuffled().take(4)
            buildList {
                add(youtube(if (Settings.value.region == Region.JP) "音楽" else "Musik"))
                add(nico("VOCALOID"))
                subs.forEach { add(channel(it)) }
                artists.forEach { add(youtube(it)) }
                add(nico("歌ってみた"))
                add(youtube("歌ってみた"))
                add(nico("音MAD"))
            }
        }
        ShortsTopic.FOLLOWING ->
            SubscriptionStore.items.value.filter { it.source == Source.YOUTUBE }.map(::channel)
        ShortsTopic.NICONICO -> listOf("VOCALOID", "歌ってみた", "音MAD", "踊ってみた", "アニメ").map(::nico)
        ShortsTopic.VOCALOID -> listOf(youtube("ボカロ"), nico("VOCALOID"), youtube("初音ミク"))
        ShortsTopic.UTATTEMITA -> listOf(youtube("歌ってみた"), nico("歌ってみた"))
        ShortsTopic.ANIME -> listOf(youtube("アニメ"), nico("アニメ"))
        ShortsTopic.GAME -> listOf(youtube("ゲーム実況"), nico("ゲーム"))
    }

    suspend fun next(): List<Track> = nextMixed(pagers, seen, perPager = 6)
}

/** Lädt je eine Seite von bis zu vier Quellen, mischt sie abwechselnd und filtert Doppelte. */
internal suspend fun nextMixed(pagers: MutableList<TrackPager>, seen: MutableSet<String>, perPager: Int): List<Track> {
    var lastError: Throwable? = null
    repeat(3) {
        val active = pagers.filter { !it.exhausted }.take(4)
        if (active.isEmpty()) return emptyList()
        val failed = java.util.Collections.synchronizedSet(HashSet<TrackPager>())
        val lists = coroutineScope {
            active.map { p ->
                async {
                    try {
                        p.take(perPager)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        failed += p
                        emptyList()
                    }
                }
            }.awaitAll()
        }
        // Rotieren, damit beim nächsten Mal andere Quellen drankommen
        pagers.removeAll(active.toSet())
        pagers.addAll(active)
        // Fällt nur eine Quelle aus, machen die anderen weiter; fallen alle aus, darf erneut versucht werden.
        if (failed.size < active.size) failed.forEach { it.abandon() }
        val result = buildList {
            for (i in 0 until perPager) lists.forEach { l -> l.getOrNull(i)?.let(::add) }
        }.filter { seen.add(it.key) }
        if (result.isNotEmpty()) return result
    }
    lastError?.let { throw it }
    return emptyList()
}
