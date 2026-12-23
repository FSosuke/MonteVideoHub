package com.fsosuke.montevideohub.data

/** Geschmack des Nutzers – ausschließlich lokal aus Verlauf und „いいね“ berechnet. */
object Taste {
    fun topArtists(n: Int): List<String> {
        val score = LinkedHashMap<String, Double>()
        fun add(t: Track, w: Double) {
            val a = t.artist.trim()
            if (a.isNotEmpty() && a != "niconico") score[a] = (score[a] ?: 0.0) + w
        }
        Favorites.items.value.take(60).forEach { add(it, 3.0) }
        History.items.value.forEachIndexed { i, t -> add(t, 1.0 + 1.0 / (i + 1)) }
        return score.entries.sortedByDescending { it.value }.take(n).map { it.key }
    }

    fun recentNico(n: Int): List<Track> =
        (History.items.value + Favorites.items.value).filter { it.source == Source.NICONICO }.distinctBy { it.key }.take(n)
}

/** Themen-Chips der Startseite (filtern den Feed an Ort und Stelle, wie bei YouTube). */
enum class HomeTopic(val nicoGenre: String?, val nicoTag: String?, val youtube: String?) {
    ALL(null, null, null),
    MUSIC("music_sound", null, "音楽 MV"),
    VOCALOID("music_sound", "VOCALOID", "ボカロ オリジナル曲"),
    UTATTEMITA("music_sound", "歌ってみた", "歌ってみた"),
    GAME("game", null, "ゲーム実況"),
    ANIME("anime", null, "アニメ 公式"),
    DANCE("dance", null, "踊ってみた"),
    YOUTUBE(null, null, null),
    NICONICO(null, null, null),
}

/** Endloser Startseiten-Feed, gemischt aus Abos, Lieblingskünstlern, Empfehlungen, Rankings und Trends. */
class HomeFeed(private val topic: HomeTopic) {
    private val seen = HashSet<String>()
    private val pagers: MutableList<TrackPager> = build().toMutableList()

    private fun ranking(genre: String, tag: String? = null, term: String = "24h") =
        TrackPager { page -> NicoSource.ranking(genre, term, tag, page) }

    private fun once(load: suspend () -> List<Track>) = TrackPager { page -> if (page == 1) load() else emptyList() }

    private fun build(): List<TrackPager> {
        val artists = Taste.topArtists(4)
        val follow = once { FeedRepository.state.value.items.take(30) }
        fun yt(q: String, music: Boolean = false) = YouTubeSource.searchPager(q, music)
        return when (topic) {
            HomeTopic.ALL -> buildList {
                add(follow)
                add(ranking("music_sound"))
                add(once { YouTubeSource.home().second })
                artists.firstOrNull()?.let { add(yt(it)) }
                Taste.recentNico(3).forEach { t -> add(once { NicoSource.related(t.id) }) }
                artists.drop(1).forEach { add(yt(it)) }
                add(ranking("music_sound", "VOCALOID", "week"))
                add(yt("J-POP 最新曲"))
                add(ranking("all"))
                add(yt("ボカロ 新曲"))
            }
            HomeTopic.YOUTUBE -> buildList {
                add(once { FeedRepository.state.value.items.filter { it.source == Source.YOUTUBE } })
                add(once { YouTubeSource.home().second })
                artists.forEach { add(yt(it)) }
                add(yt("J-POP 最新曲"))
                add(yt("MV 公式"))
            }
            HomeTopic.NICONICO -> buildList {
                add(once { FeedRepository.state.value.items.filter { it.source == Source.NICONICO } })
                Taste.recentNico(3).forEach { t -> add(once { NicoSource.related(t.id) }) }
                add(ranking("music_sound"))
                add(ranking("all"))
                add(ranking("music_sound", "VOCALOID", "week"))
                add(ranking("entertainment"))
            }
            else -> listOfNotNull(
                topic.nicoGenre?.let { ranking(it, topic.nicoTag) },
                topic.youtube?.let { yt(it) },
                topic.nicoGenre?.let { ranking(it, topic.nicoTag, "week") },
            )
        }
    }

    suspend fun next(): List<Track> = nextMixed(pagers, seen, perPager = 5)
}
