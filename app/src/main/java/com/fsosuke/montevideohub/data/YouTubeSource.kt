package com.fsosuke.montevideohub.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabExtractor
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException

object YouTubeSource {
    private val service get() = ServiceList.YouTube

    /** musicOnly = YouTube-Music-Suche nach Songs, sonst normale Videosuche. */
    suspend fun search(query: String, musicOnly: Boolean): List<Track> = withContext(Dispatchers.IO) {
        val filter = if (musicOnly) {
            YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
        } else {
            YoutubeSearchQueryHandlerFactory.VIDEOS
        }
        val extractor = service.getSearchExtractor(query, listOf(filter), "")
        extractor.fetchPage()
        extractor.initialPage.items.toTracks()
    }

    /** Suche mit Folgeseiten für endloses Scrollen. */
    fun searchPager(query: String, musicOnly: Boolean): TrackPager {
        val filter = if (musicOnly) YoutubeSearchQueryHandlerFactory.MUSIC_SONGS else YoutubeSearchQueryHandlerFactory.VIDEOS
        var extractor: SearchExtractor? = null
        var nextPage: Page? = null
        return TrackPager { page ->
            withContext(Dispatchers.IO) {
                val e = extractor
                val result = if (e == null || page == 1) {
                    service.getSearchExtractor(query, listOf(filter), "").also { it.fetchPage(); extractor = it }.initialPage
                } else {
                    val p = nextPage ?: return@withContext emptyList()
                    e.getPage(p)
                }
                nextPage = result.nextPage
                result.items.toTracks()
            }
        }
    }

    /** Kanalseite: Profil und Videos mit Folgeseiten. */
    suspend fun channelProfile(ref: String): ChannelProfile = withContext(Dispatchers.IO) {
        val url = if (ref.startsWith("UC")) "https://www.youtube.com/channel/$ref" else ref
        val info = ChannelInfo.getInfo(service, url)
        ChannelProfile(
            Subscription(
                source = Source.YOUTUBE,
                id = channelIdFromUrl(info.url).takeIf { it.startsWith("UC") } ?: info.id.substringAfterLast('/'),
                name = info.name,
                avatar = info.avatars.maxByOrNull { it.height }?.url,
            ),
            followers = info.subscriberCount,
            banner = info.banners.maxByOrNull { it.width }?.url,
            description = info.description.orEmpty(),
        )
    }

    fun channelPager(sub: Subscription): TrackPager {
        var extractor: ChannelTabExtractor? = null
        var nextPage: Page? = null
        return TrackPager { page ->
            withContext(Dispatchers.IO) {
                val e = extractor
                val result = if (e == null || page == 1) {
                    val info = ChannelInfo.getInfo(service, "https://www.youtube.com/channel/${sub.id}")
                    val tab = info.tabs.firstOrNull { ChannelTabs.VIDEOS in it.contentFilters }
                        ?: return@withContext channelFeed(sub.id)
                    service.getChannelTabExtractor(tab).also { it.fetchPage(); extractor = it }.initialPage
                } else {
                    val p = nextPage ?: return@withContext emptyList()
                    e.getPage(p)
                }
                nextPage = result.nextPage
                result.items.toTracks().map {
                    it.copy(artist = it.artist.ifBlank { sub.name }, channelId = sub.id, channelAvatar = sub.avatar)
                }
            }
        }
    }

    /**
     * Startseite: YouTube-Trends (Kiosk). Bevorzugt den Musik-Kiosk, falls vorhanden.
     * Liefert Titel des Abschnitts + Titel.
     */
    suspend fun home(): Pair<String, List<Track>> = withContext(Dispatchers.IO) {
        val kiosks = service.kioskList
        val ids = kiosks.availableKiosks.toList()
        // Nur Musik-Trends: die allgemeinen Listen sind Gaming, Podcasts oder Livestreams
        val order = ids.filter { it.contains("music", ignoreCase = true) }
        for (id in order) {
            val result = runCatching {
                val extractor = kiosks.getExtractorById(id, null)
                extractor.fetchPage()
                val name = runCatching { extractor.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Trends"
                // Livestreams (Dauer unbekannt) würden den Feed mit Dauersendungen füllen
                name to extractor.initialPage.items.toTracks().filter { it.durationSec > 0 }
            }.getOrNull()
            if (result != null && result.second.isNotEmpty()) return@withContext result
        }
        // YouTube liefert die Musik-Trends oft leer: dann aktuelle Songs über die YouTube-Music-Suche
        val query = if (Settings.value.region == Region.JP) "J-POP 最新曲" else "Top Hits"
        "YouTube Music" to search(query, musicOnly = true)
    }

    /** „…/channel/UCxxxx“ → „UCxxxx“; sonst die URL selbst (wird beim Abonnieren aufgelöst). */
    fun channelIdFromUrl(url: String): String =
        Regex("""/channel/(UC[A-Za-z0-9_-]{22})""").find(url)?.groupValues?.get(1) ?: url

    /** Kanal-Infos für ein Abo (ID, Name, Avatar). [ref] = UC-ID oder Kanal-URL. */
    suspend fun channel(ref: String): Subscription = withContext(Dispatchers.IO) {
        val url = if (ref.startsWith("UC")) "https://www.youtube.com/channel/$ref" else ref
        val info = ChannelInfo.getInfo(service, url)
        Subscription(
            source = Source.YOUTUBE,
            id = channelIdFromUrl(info.url).takeIf { it.startsWith("UC") } ?: info.id.substringAfterLast('/'),
            name = info.name,
            avatar = info.avatars.maxByOrNull { it.height }?.url,
        )
    }

    /** Kanalsuche (für „Kanal hinzufügen“). */
    suspend fun searchChannels(query: String): List<Subscription> = withContext(Dispatchers.IO) {
        val extractor = service.getSearchExtractor(query, listOf(YoutubeSearchQueryHandlerFactory.CHANNELS), "")
        extractor.fetchPage()
        extractor.initialPage.items.filterIsInstance<ChannelInfoItem>().map { c ->
            Subscription(
                source = Source.YOUTUBE,
                id = channelIdFromUrl(c.url),
                name = c.name,
                avatar = c.thumbnails.maxByOrNull { it.height }?.url,
                subscribers = c.subscriberCount,
            )
        }
    }

    /** Neueste Videos eines Kanals über den RSS-Feed (schnell, ohne Extraktor). */
    suspend fun channelFeed(channelId: String): List<Track> = withContext(Dispatchers.IO) {
        val xml = Http.client.newCall(
            okhttp3.Request.Builder().url("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId").build()
        ).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} (Kanal-Feed)")
            r.body?.string().orEmpty()
        }
        parseRss(xml, channelId)
    }

    fun parseRss(xml: String, channelId: String): List<Track> {
        fun tag(block: String, name: String) =
            Regex("<$name[^>]*>([\\s\\S]*?)</$name>").find(block)?.groupValues?.get(1)?.trim()
        fun unescape(s: String) = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'")
        val author = tag(xml.substringBefore("<entry>"), "name")?.let(::unescape).orEmpty()
        return Regex("<entry>([\\s\\S]*?)</entry>").findAll(xml).mapNotNull { m ->
            val e = m.groupValues[1]
            val id = tag(e, "yt:videoId") ?: return@mapNotNull null
            Track(
                source = Source.YOUTUBE,
                id = id,
                title = unescape(tag(e, "title").orEmpty()),
                artist = author,
                durationSec = -1,
                thumbnail = Regex("""<media:thumbnail url="([^"]+)"""").find(e)?.groupValues?.get(1),
                views = Regex("""<media:statistics views="(\d+)"""").find(e)?.groupValues?.get(1)?.toLongOrNull() ?: -1,
                channelId = channelId,
                uploadedAt = parseIsoDate(tag(e, "published")),
            )
        }.toList()
    }

    // Kleiner Cache, damit Wiedergabe, Details und Downloads nicht mehrfach dieselbe Seite laden.
    private val infoCache = object : LinkedHashMap<String, Pair<Long, StreamInfo>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, StreamInfo>>?) = size > 20
    }

    /** Abgelaufene Stream-Links verwerfen (vor einem erneuten Versuch). */
    fun invalidate(id: String) {
        synchronized(infoCache) { infoCache.remove(id) }
    }

    private fun info(id: String): StreamInfo {
        val now = System.currentTimeMillis()
        synchronized(infoCache) {
            infoCache[id]?.takeIf { now - it.first < 30 * 60 * 1000 }?.let { return it.second }
        }
        val info = StreamInfo.getInfo(service, "https://www.youtube.com/watch?v=$id")
        synchronized(infoCache) { infoCache[id] = now to info }
        return info
    }

    /** Tags, Zahlen und ähnliche Videos für die Wiedergabeseite. */
    suspend fun details(id: String): VideoDetails = withContext(Dispatchers.IO) {
        val info = info(id)
        VideoDetails(
            views = info.viewCount,
            likes = info.likeCount,
            uploadedAt = runCatching { info.uploadDate?.offsetDateTime()?.toInstant()?.toEpochMilli() }.getOrNull() ?: -1,
            tags = info.tags.orEmpty().take(12),
            description = info.description?.let { stripHtml(it.content.orEmpty()) }.orEmpty(),
            durationSec = info.duration,
            ownerId = info.uploaderUrl?.let(::channelIdFromUrl),
            followers = info.uploaderSubscriberCount,
            ownerName = info.uploaderName,
            ownerAvatar = runCatching { info.uploaderAvatars.maxByOrNull { it.height }?.url }.getOrNull(),
            related = runCatching { info.relatedItems.toTracks() }.getOrDefault(emptyList()).filter { it.id != id },
        )
    }

    /** Verfügbare Kiosk-IDs (für Diagnose). */
    fun kioskIds(): List<String> = service.kioskList.availableKiosks.toList()

    private fun List<*>.toTracks(): List<Track> =
        filterIsInstance<StreamInfoItem>()
            .mapNotNull { item ->
                val id = runCatching { service.streamLHFactory.getId(item.url) }.getOrNull()
                    ?: return@mapNotNull null
                Track(
                    source = Source.YOUTUBE,
                    id = id,
                    title = item.name.orEmpty(),
                    artist = item.uploaderName.orEmpty().removeSuffix(" - Topic"),
                    durationSec = item.duration,
                    // YouTube Music liefert nur winzige Bilder (120 px); hqdefault gibt es für jedes Video
                    thumbnail = item.thumbnails.maxByOrNull { it.height }?.takeIf { it.height >= 180 }?.url
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                    views = item.viewCount,
                    isShort = item.isShortFormContent,
                    uploadedAt = runCatching { item.uploadDate?.offsetDateTime()?.toInstant()?.toEpochMilli() }.getOrNull() ?: -1,
                    channelId = item.uploaderUrl?.let(::channelIdFromUrl),
                    channelAvatar = runCatching { item.uploaderAvatars.maxByOrNull { it.height }?.url }.getOrNull(),
                )
            }

    /**
     * Bester Audiostream + passender Videostream (max. 1080p, Display des Xperia 5 V).
     * Keine Werbung – wir spielen die Streams direkt ab. Im Audio-Modus wird das Video nicht geladen.
     */
    suspend fun resolve(id: String, maxHeight: Int = Settings.value.maxVideoHeight): ResolvedStream = withContext(Dispatchers.IO) {
        val info = info(id)
        val best = info.audioStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.averageBitrate }
        val video = info.videoOnlyStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && minOf(it.height, it.width.takeIf { w -> w > 0 } ?: it.height) in 1..maxHeight }
            .sortedWith(
                compareByDescending<VideoStream> { it.height }
                    .thenBy { codecRank(it.codec) }
                    .thenByDescending { it.fps }
            )
            .firstOrNull()
            ?: info.videoStreams
                .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .maxByOrNull { it.height }
        when {
            best != null -> ResolvedStream(best.content, null, video?.content)
            !info.hlsUrl.isNullOrBlank() -> ResolvedStream(info.hlsUrl, "application/x-mpegURL")
            else -> throw IOException("Kein abspielbarer Audiostream gefunden")
        }
    }

    /** Streams für einen Download: M4A-Audio + (optional) H.264-Video, damit sie in MP4 passen. */
    data class DownloadStreams(val audioUrl: String, val videoUrl: String?, val muxedVideoUrl: String?)

    suspend fun downloadStreams(id: String, withVideo: Boolean, maxHeight: Int): DownloadStreams =
        withContext(Dispatchers.IO) {
            val info = info(id)
            val progressive = info.audioStreams.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            val audio = progressive.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
                ?: throw IOException("Kein M4A-Audiostream verfügbar")
            if (!withVideo) return@withContext DownloadStreams(audio.content, null, null)
            val video = info.videoOnlyStreams
                .filter {
                    it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
                        it.height in 1..maxHeight && it.codec?.startsWith("avc") == true
                }
                .maxByOrNull { it.height }
            val muxed = info.videoStreams
                .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.format == MediaFormat.MPEG_4 }
                .maxByOrNull { it.height }
            if (video == null && muxed == null) throw IOException("Kein MP4-Videostream verfügbar")
            DownloadStreams(audio.content, video?.content, muxed?.content)
        }

    /** H.264 und VP9 laufen überall in Hardware; AV1 nur als Ausweichlösung. */
    private fun codecRank(codec: String?): Int = when {
        codec == null -> 1
        codec.startsWith("avc") -> 0
        codec.startsWith("vp9") || codec.startsWith("vp09") -> 0
        codec.startsWith("av01") -> 2
        else -> 1
    }
}
