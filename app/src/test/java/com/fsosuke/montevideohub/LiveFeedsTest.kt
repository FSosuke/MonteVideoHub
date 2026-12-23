package com.fsosuke.montevideohub

import com.fsosuke.montevideohub.data.HomeFeed
import com.fsosuke.montevideohub.data.HomeTopic
import com.fsosuke.montevideohub.data.Http
import com.fsosuke.montevideohub.data.NewPipeDownloader
import com.fsosuke.montevideohub.data.NicoSort
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.ShortsFeed
import com.fsosuke.montevideohub.data.ShortsTopic
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Subscription
import com.fsosuke.montevideohub.data.Suggestions
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.YouTubeShorts
import com.fsosuke.montevideohub.data.YouTubeSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

/** Echte Netzwerk-Tests für Shorts, Startseiten-Feed, Suche und Kanalseiten (nur mit LIVE_TESTS=1). */
class LiveFeedsTest {
    @Before
    fun setUp() {
        assumeTrue("Live-Tests deaktiviert", System.getenv("LIVE_TESTS") == "1")
        NewPipe.init(NewPipeDownloader(Http.client), Localization("ja", "JP"), ContentCountry("JP"))
    }

    private fun show(name: String, l: List<Track>) {
        println("$name: ${l.size} (YT ${l.count { it.source == Source.YOUTUBE }} / nico ${l.count { it.source == Source.NICONICO }})")
        l.take(4).forEach { println("   ${it.source.name.take(2)} ${it.id} | ${it.title.take(40)} | ${it.artist.take(16)} | ${it.views} | ${it.durationSec}s") }
    }

    @Test
    fun shorts(): Unit = runBlocking {
        val first = YouTubeShorts.search("ボカロ")
        show("Shorts-Suche", first.items)
        val second = YouTubeShorts.search("ボカロ", first.continuation)
        show("Shorts-Suche Seite 2", second.items)
        assertTrue(first.items.size > 10 && second.items.isNotEmpty())
        assertTrue("Seite 2 ist nicht neu", second.items.any { s -> first.items.none { it.id == s.id } })
        assertTrue("Aufrufe fehlen", first.items.count { it.views > 0 } > first.items.size / 2)
        val channel = YouTubeShorts.channel("UCvpredjG93ifbCP1Y77JyFA", "YOASOBI")
        show("Kanal-Shorts", channel.items)
        assertTrue(channel.items.isNotEmpty())
        val feed = ShortsFeed(ShortsTopic.FOR_YOU)
        val a = feed.next()
        val b = feed.next()
        show("Shorts-Feed 1", a)
        show("Shorts-Feed 2", b)
        assertTrue(a.any { it.source == Source.YOUTUBE } && a.any { it.source == Source.NICONICO })
        assertEquals("Doppelte im Feed", a.size + b.size, (a + b).map { it.key }.toSet().size)
        assertTrue(a.filter { it.source == Source.NICONICO }.all { it.durationSec <= 60 })
    }

    @Test
    fun homeFeed(): Unit = runBlocking {
        for (topic in listOf(HomeTopic.ALL, HomeTopic.VOCALOID, HomeTopic.GAME, HomeTopic.YOUTUBE)) {
            val feed = HomeFeed(topic)
            val a = feed.next()
            val b = feed.next()
            show("Start $topic 1", a)
            show("Start $topic 2", b)
            assertTrue("$topic leer", a.size >= 5 && b.isNotEmpty())
        }
    }

    @Test
    fun searchPagingAndSuggestions(): Unit = runBlocking {
        val pager = YouTubeSource.searchPager("初音ミク", false)
        val a = pager.next(); val b = pager.next()
        show("YT-Suche 1", a); show("YT-Suche 2", b)
        assertTrue(b.any { n -> a.none { it.id == n.id } })
        for (s in NicoSort.entries) show("nico $s", NicoSource.query(keyword = "初音ミク", sort = s))
        show("nico Tag", NicoSource.query(tag = "VOCALOID", page = 2))
        println("Tags: ${NicoSource.popularTags("music_sound")}")
        val sug = Suggestions.load("初音")
        println("Vorschläge: $sug")
        assertTrue(sug.size > 5)
    }

    @Test
    fun trendsAndBlockedVideos(): Unit = runBlocking {
        println("Kioske: ${org.schabi.newpipe.extractor.ServiceList.YouTube.kioskList.availableKiosks}")
        val (name, tracks) = YouTubeSource.home()
        show("Trends „$name“", tracks)
        assertTrue(tracks.isNotEmpty() && tracks.all { it.durationSec > 0 })
        val e = runCatching { NicoSource.resolve("so47198243") }.exceptionOrNull()
        println("Nur in Japan: ${e?.message}")
    }

    @Test
    fun channels(): Unit = runBlocking {
        val p = YouTubeSource.channelProfile("UCvpredjG93ifbCP1Y77JyFA")
        println("Kanal: ${p.subscription.name} ${p.followers} banner=${p.banner != null} ${p.description.take(40)}")
        val pager = YouTubeSource.channelPager(Subscription(Source.YOUTUBE, "UCvpredjG93ifbCP1Y77JyFA", "YOASOBI"))
        val a = pager.next(); val b = pager.next()
        show("Kanalvideos 1", a); show("Kanalvideos 2", b)
        assertTrue(a.isNotEmpty() && b.isNotEmpty())
        val u = NicoSource.user("449061")
        println("nico: ${u.subscription.name} ${u.followers} ${u.description.take(60)}")
        show("nico Nutzer S.2", NicoSource.userVideos("449061", 2))
    }

    @Test
    fun youtubeShortStream(): Unit = runBlocking {
        val r = runCatching { YouTubeSource.resolve(YouTubeShorts.search("音楽").items.first().id, 720) }
        println("Short-Stream: ${r.getOrNull()?.let { "Ton=${it.uri.take(60)} Bild=${it.videoUri?.take(60)}" }} ${r.exceptionOrNull() ?: ""}")
    }
}
