package com.fsosuke.montevideohub.data

enum class Source(val label: String) {
    YOUTUBE("YouTube"),
    NICONICO("niconico"),
}

enum class SourceFilter(val label: String) {
    ALL("Alle"),
    YOUTUBE("YouTube"),
    NICONICO("niconico"),
}

data class Track(
    val source: Source,
    /** YouTube-Video-ID bzw. niconico-ID (z. B. sm9). */
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val thumbnail: String?,
    val views: Long,
    /** YouTube: Kanal-ID (UC…) bzw. Kanal-URL; niconico: Nutzer-ID. null = unbekannt. */
    val channelId: String? = null,
    val channelAvatar: String? = null,
    /** Veröffentlichungszeitpunkt (Epoch-ms), -1 = unbekannt */
    val uploadedAt: Long = -1,
    /** Anzahl Kommentare / Likes (niconico), -1 = unbekannt */
    val comments: Long = -1,
    val likes: Long = -1,
    /** Hochkant-Kurzvideo (YouTube Short bzw. kurzer niconico-Clip) */
    val isShort: Boolean = false,
) {
    /** Eindeutiger Schlüssel, wird auch als Media3-mediaId verwendet. */
    val key: String get() = "${source.name}:$id"
}

/**
 * @param uri Audio- (bzw. kombinierter HLS-) Stream
 * @param videoUri separater Videostream (YouTube liefert Bild und Ton getrennt), sonst null
 */
data class ResolvedStream(val uri: String, val mimeType: String?, val videoUri: String? = null)

/** Zusatzinfos für die Wiedergabeseite (Tags, Zahlen, ähnliche Videos, niconico-Kommentare). */
data class VideoDetails(
    val views: Long = -1,
    val likes: Long = -1,
    val comments: Long = -1,
    val mylists: Long = -1,
    val uploadedAt: Long = -1,
    val tags: List<String> = emptyList(),
    val description: String = "",
    val durationSec: Long = -1,
    val ownerId: String? = null,
    val followers: Long = -1,
    val ownerName: String? = null,
    val ownerAvatar: String? = null,
    val related: List<Track> = emptyList(),
    val danmaku: List<NicoComment> = emptyList(),
)

/** Ein niconico-Kommentar: Zeitpunkt im Video, Text, Befehle (Farbe, Größe, Position). */
data class NicoComment(val vposMs: Long, val body: String, val commands: List<String>)
