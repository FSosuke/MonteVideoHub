package com.fsosuke.montevideohub.data

import com.fsosuke.montevideohub.ui.msg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * niconico:
 *  - Suche über nvapi (dieselbe API wie die Suchseite von nicovideo.jp)
 *  - Wiedergabe über die Gast-Watch-API v3 + "domand"-HLS-Freigabe (wie im Browser)
 */
object NicoSource {
    private const val SEARCH_URL = "https://nvapi.nicovideo.jp/v2/search/video"

    private fun Request.Builder.nicoApiHeaders() = apply {
        header("X-Frontend-Id", "6")
        header("X-Frontend-Version", "0")
        header("X-Niconico-Language", "ja-jp")
        header("Referer", "https://www.nicovideo.jp/")
        header("Origin", "https://www.nicovideo.jp")
    }

    /** Gleiche Suche wie auf nicovideo.jp (liefert auch Uploader-Namen). */
    suspend fun search(query: String, musicOnly: Boolean): List<Track> =
        query(keyword = query, genre = if (musicOnly) "music_sound" else null)

    /** Suche nach Stichwort oder exaktem Tag, mit Sortierung, Seiten und Längenfilter. */
    suspend fun query(
        keyword: String? = null,
        tag: String? = null,
        sort: NicoSort = NicoSort.HOT,
        page: Int = 1,
        genre: String? = null,
        minDurationSec: Int? = null,
        maxDurationSec: Int? = null,
    ): List<Track> = withContext(Dispatchers.IO) {
        val url = SEARCH_URL.toHttpUrl().newBuilder()
            .addQueryParameter(if (tag != null) "tag" else "keyword", tag ?: keyword.orEmpty())
            .addQueryParameter("sortKey", sort.key)
            .addQueryParameter("sortOrder", if (sort == NicoSort.HOT) "none" else "desc")
            .addQueryParameter("pageSize", "30")
            .addQueryParameter("page", page.toString())
            .apply {
                if (genre != null) addQueryParameter("genres", genre)
                if (minDurationSec != null) addQueryParameter("minDuration", minDurationSec.toString())
                if (maxDurationSec != null) addQueryParameter("maxDuration", maxDurationSec.toString())
            }
            .build()
        parseItems(
            Http.json(Request.Builder().url(url).nicoApiHeaders().build())
                .getJSONObject("data")
                .optJSONArray("items")
        )
    }

    /** Beliebte Tags eines Genres (für die Tag-Leiste im Ranking). */
    suspend fun popularTags(genre: String): List<String> = withContext(Dispatchers.IO) {
        val a = Http.json(
            Request.Builder().url("https://nvapi.nicovideo.jp/v1/genres/$genre/popular-tags").nicoApiHeaders().build()
        ).getJSONObject("data").getJSONArray("tags")
        (0 until a.length()).map { a.getString(it) }
    }

    /** Profil eines Nutzers. */
    suspend fun user(id: String): ChannelProfile = withContext(Dispatchers.IO) {
        val u = Http.json(Request.Builder().url("https://nvapi.nicovideo.jp/v1/users/$id").nicoApiHeaders().build())
            .getJSONObject("data").getJSONObject("user")
        ChannelProfile(
            Subscription(Source.NICONICO, id, u.optString("nickname"), u.optJSONObject("icons")?.optString("large")),
            followers = u.optLong("followerCount", -1),
            banner = null,
            description = stripHtml(u.optString("description")),
        )
    }

    /**
     * Ranking, z. B. genre = "music_sound" oder "all"; term = "hour" | "24h" | "week" | "month" | "total";
     * tag = Tag-Ranking innerhalb des Genres (z. B. „VOCALOID“).
     */
    suspend fun ranking(genre: String = "music_sound", term: String = "24h", tag: String? = null, page: Int = 1): List<Track> = withContext(Dispatchers.IO) {
        val url = "https://nvapi.nicovideo.jp/v1/ranking/genre/$genre".toHttpUrl().newBuilder()
            .addQueryParameter("term", term)
            .addQueryParameter("page", page.toString())
            .apply { if (tag != null) addQueryParameter("tag", tag) }
            .build()
        parseItems(
            Http.json(Request.Builder().url(url).nicoApiHeaders().build())
                .getJSONObject("data")
                .optJSONArray("items")
        )
    }

    /** Neueste Videos eines Nutzers (für Abos). */
    suspend fun userVideos(userId: String, page: Int = 1): List<Track> = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://nvapi.nicovideo.jp/v3/users/$userId/videos",
            "https://nvapi.nicovideo.jp/v1/users/$userId/videos",
        )
        var last: Exception? = null
        for (base in urls) {
            try {
                val url = base.toHttpUrl().newBuilder()
                    .addQueryParameter("sortKey", "registeredAt")
                    .addQueryParameter("sortOrder", "desc")
                    .addQueryParameter("pageSize", "20")
                    .addQueryParameter("page", page.toString())
                    .build()
                val items = Http.json(Request.Builder().url(url).nicoApiHeaders().build())
                    .getJSONObject("data").optJSONArray("items")
                return@withContext parseItems(items)
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("Unbekannter Fehler")
    }

    /** Gemeinsames Format von Suche, Ranking und Nutzer-Videos (ggf. in "essential" verpackt). */
    private fun parseItems(items: JSONArray?): List<Track> =
        items.objects()
            .map { it.optJSONObject("essential") ?: it.optJSONObject("content") ?: it }
            .filter { !it.optBoolean("isPaymentRequired") && it.optString("id").matches(Regex("[a-z]{2}\\d+")) }
            .map { o ->
                val owner = o.optJSONObject("owner")
                val thumb = o.optJSONObject("thumbnail")
                Track(
                    source = Source.NICONICO,
                    id = o.getString("id"),
                    title = o.optString("title"),
                    artist = owner?.optString("name")?.takeIf { it.isNotBlank() && it != "null" } ?: "niconico",
                    durationSec = o.optLong("duration", -1),
                    thumbnail = listOf("largeUrl", "listingUrl", "url")
                        .firstNotNullOfOrNull { k -> thumb?.optString(k)?.takeIf { it.isNotBlank() && it != "null" } },
                    views = o.optJSONObject("count")?.optLong("view", -1) ?: -1,
                    comments = o.optJSONObject("count")?.optLong("comment", -1) ?: -1,
                    likes = o.optJSONObject("count")?.optLong("like", -1) ?: -1,
                    channelId = owner?.takeIf { it.optString("ownerType") == "user" }?.optString("id")
                        ?.takeIf { it.isNotBlank() && it != "null" },
                    channelAvatar = owner?.optString("iconUrl")?.takeIf { it.isNotBlank() && it != "null" },
                    uploadedAt = parseIsoDate(o.optString("registeredAt")),
                )
            }

    /** Tags, Zahlen, Kommentare (弾幕) und ähnliche Videos für die Wiedergabeseite. */
    suspend fun details(id: String): VideoDetails = withContext(Dispatchers.IO) {
        val api = watchData(id, randomTrackId())
        val video = api.optJSONObject("video")
        val count = video?.optJSONObject("count")
        val owner = api.optJSONObject("owner")
        val channel = api.optJSONObject("channel")
        val tags = api.optJSONObject("tag")?.optJSONArray("items").objects()
            .mapNotNull { it.optString("name").takeIf { n -> n.isNotBlank() } }
        val danmaku = runCatching { comments(api) }.getOrDefault(emptyList())
        val related = runCatching { related(id) }.getOrElse {
            tags.firstOrNull()?.let { tag -> runCatching { search(tag, false) }.getOrNull() }.orEmpty()
        }.filter { it.id != id }
        VideoDetails(
            views = count?.optLong("view", -1) ?: -1,
            likes = count?.optLong("like", -1) ?: -1,
            comments = count?.optLong("comment", -1) ?: -1,
            mylists = count?.optLong("mylist", -1) ?: -1,
            uploadedAt = parseIsoDate(video?.optString("registeredAt")),
            tags = tags,
            description = stripHtml(video?.optString("description").orEmpty()),
            durationSec = video?.optLong("duration", -1) ?: -1,
            ownerId = owner?.optString("id")?.takeIf { it.isNotBlank() && it != "null" },
            ownerName = owner?.optString("nickname")?.takeIf { it.isNotBlank() && it != "null" }
                ?: channel?.optString("name")?.takeIf { it.isNotBlank() && it != "null" },
            ownerAvatar = owner?.optString("iconUrl")?.takeIf { it.isNotBlank() && it != "null" },
            related = related,
            danmaku = danmaku,
        )
    }

    /** Kommentare über den nv-comment-Server (wie im Browser). */
    private fun comments(api: JSONObject): List<NicoComment> {
        val nv = api.optJSONObject("comment")?.optJSONObject("nvComment") ?: return emptyList()
        val body = JSONObject()
            .put("params", nv.getJSONObject("params"))
            .put("threadKey", nv.optString("threadKey"))
            .put("additionals", JSONObject())
            .toString()
            .toRequestBody("application/json".toMediaType())
        val json = Http.json(
            Request.Builder()
                .url(nv.getString("server").trimEnd('/') + "/v1/threads")
                .post(body)
                .nicoApiHeaders()
                .build()
        )
        return json.getJSONObject("data").optJSONArray("threads").objects()
            .flatMap { t -> t.optJSONArray("comments").objects() }
            .mapNotNull { c ->
                val text = c.optString("body").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                NicoComment(
                    vposMs = c.optLong("vposMs"),
                    body = text,
                    commands = c.optJSONArray("commands")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
                )
            }
            .sortedBy { it.vposMs }
    }

    /** Empfehlungen zu einem Video (wie „関連動画“ auf der Wiedergabeseite). */
    suspend fun related(id: String): List<Track> = withContext(Dispatchers.IO) {
        val url = "https://nvapi.nicovideo.jp/v1/recommend".toHttpUrl().newBuilder()
            .addQueryParameter("recipeId", "video_watch_recommendation")
            .addQueryParameter("videoId", id)
            .addQueryParameter("limit", "25")
            .addQueryParameter("site", "nicovideo")
            .addQueryParameter("_frontendId", "6")
            .addQueryParameter("_frontendVersion", "0")
            .build()
        val items = Http.json(Request.Builder().url(url).nicoApiHeaders().build())
            .getJSONObject("data").optJSONArray("items")
        parseItems(items).ifEmpty { throw IOException("Keine Empfehlungen") }
    }

    suspend fun resolve(id: String): ResolvedStream = withContext(Dispatchers.IO) {
        val trackId = randomTrackId()
        val api = watchData(id, trackId)

        val domand = api.optJSONObject("media")?.optJSONObject("domand")
            ?: throw IOException(loginNeeded())

        val audio = domand.optJSONArray("audios").objects()
            .filter { it.optBoolean("isAvailable") }
            .maxByOrNull { it.optInt("bitRate") }
            ?: throw IOException(msg("no audio available", "kein Ton verfügbar", "音声がありません"))
        // Alle verfügbaren Videoqualitäten anfordern – der Player wählt passend zur Verbindung.
        // Im Audio-Modus ist die Videospur deaktiviert und wird gar nicht geladen.
        val videos = domand.optJSONArray("videos").objects()
            .filter { it.optBoolean("isAvailable") }
            .ifEmpty { throw IOException(msg("no video available", "kein Bild verfügbar", "映像がありません")) }

        val accessKey = domand.getString("accessRightKey")
        val actionTrackId = api.optJSONObject("client")?.optString("watchTrackId")
            ?.takeIf { it.isNotBlank() } ?: trackId

        val body = JSONObject()
            .put("outputs", JSONArray().apply {
                videos.forEach { put(JSONArray().put(it.getString("id")).put(audio.getString("id"))) }
            })
            .toString()
            .toRequestBody("application/json".toMediaType())

        val hlsUrl = "https://nvapi.nicovideo.jp/v1/watch/$id/access-rights/hls".toHttpUrl()
            .newBuilder()
            .addQueryParameter("actionTrackId", actionTrackId)
            .build()
        val response = Http.json(
            Request.Builder()
                .url(hlsUrl)
                .post(body)
                .nicoApiHeaders()
                .header("X-Access-Right-Key", accessKey)
                .header("X-Request-With", "https://www.nicovideo.jp")
                .build()
        )
        // Die Antwort setzt das Cookie `domand_bid`, das Http.client automatisch weiterverwendet.
        val contentUrl = response.getJSONObject("data").getString("contentUrl")
        ResolvedStream(contentUrl, "application/x-mpegURL")
    }

    /**
     * Watch-Daten: angemeldet über /api/watch/v3 (Login-Videos, Premium-Qualität),
     * sonst bzw. als Fallback über die Gast-API.
     * Hinweis: "/watch/<id>?responseType=json" antwortet inzwischen mit HTTP 400.
     */
    private fun watchData(id: String, trackId: String): JSONObject {
        fun load(path: String) = Http.json(
            Request.Builder()
                .url(
                    "https://www.nicovideo.jp/api/watch/$path/$id".toHttpUrl().newBuilder()
                        .addQueryParameter("_frontendId", "6")
                        .addQueryParameter("_frontendVersion", "0")
                        .addQueryParameter("actionTrackId", trackId)
                        .build()
                )
                .nicoApiHeaders()
                .build()
        ).getJSONObject("data")

        if (NicoAccount.isLoggedIn) {
            runCatching { return load("v3") }
        }
        return try {
            load("v3_guest")
        } catch (e: ApiException) {
            throw when {
                e.reason == "DOMESTIC_VIDEO" -> IOException(msg("niconico only shows this video in Japan", "niconico zeigt dieses Video nur in Japan", "日本国内でのみ視聴できる動画です"), e)
                e.reason.contains("PREMIUM") || e.reason.contains("LOGIN") || e.reason.contains("MEMBER") || e.reason.contains("PPV") -> IOException(loginNeeded(), e)
                e.reason.contains("DELETED") || e.reason.contains("HIDDEN") || e.code == "NOT_FOUND" -> IOException(msg("this video was removed", "dieses Video wurde entfernt", "この動画は削除されました"), e)
                else -> e
            }
        }
    }

    private fun loginNeeded() =
        msg("needs a niconico account or premium", "nur mit niconico-Konto bzw. Premium", "ログインまたはプレミアム会員が必要です")

    private fun randomTrackId(): String {
        val chars = ('a'..'z') + ('A'..'Z') + ('0'..'9')
        val prefix = (1..10).map { chars.random() }.joinToString("")
        return "${prefix}_${System.currentTimeMillis()}"
    }
}

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** ISO-8601 („2026-10-30T19:32:08+09:00“) → Epoch-ms, -1 bei Fehler. */
internal fun parseIsoDate(value: String?): Long =
    runCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrDefault(-1L)

enum class NicoSort(val key: String) {
    HOT("hot"), NEW("registeredAt"), VIEWS("viewCount"), COMMENTS("commentCount"), LIKES("likeCount"), MYLISTS("mylistCount"),
}

/** Kanal- bzw. Nutzerseite. */
data class ChannelProfile(
    val subscription: Subscription,
    val followers: Long,
    val banner: String?,
    val description: String,
)

/** HTML-Beschreibung → lesbarer Text. */
internal fun stripHtml(html: String): String = html
    .replace(Regex("(?i)<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
    .replace("&amp;", "&")
    .trim()
