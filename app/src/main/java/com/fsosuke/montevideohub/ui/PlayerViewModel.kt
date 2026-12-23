package com.fsosuke.montevideohub.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.History
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.SearchRepository
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.VideoDetails
import com.fsosuke.montevideohub.data.YouTubeSource
import com.fsosuke.montevideohub.download.DownloadEntry
import com.fsosuke.montevideohub.playback.MediaItems
import com.fsosuke.montevideohub.playback.PlayerConnection
import com.fsosuke.montevideohub.playback.PlayerProgress
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.playback.QueueEntry
import com.fsosuke.montevideohub.playback.toTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsState(
    val key: String? = null,
    val loading: Boolean = false,
    val details: VideoDetails? = null,
    val error: String? = null,
)

/** Sleep-Timer: feste Uhrzeit oder „nach diesem Titel“. */
sealed interface SleepTimer {
    data class At(val epochMs: Long) : SleepTimer
    data object EndOfTrack : SleepTimer
}

/**
 * Steuert die Wiedergabe. Im Player liegen nur bereits aufgelöste Titel; alles Weitere wartet in
 * [upNext] und wird immer genau einen Titel im Voraus geladen (Stream-Links laufen sonst ab).
 */
class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val connection = PlayerConnection(app, viewModelScope)
    val state: StateFlow<PlayerUiState> = connection.state
    val progress: StateFlow<PlayerProgress> = connection.progress
    val player: StateFlow<Player?> = connection.player

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Keys der Titel, deren Stream gerade aufgelöst wird (für Ladeanzeigen). */
    private val _resolving = MutableStateFlow<Set<String>>(emptySet())
    val resolving: StateFlow<Set<String>> = _resolving.asStateFlow()

    /** Vorgemerkte Titel, die noch nicht im Player liegen. */
    private val _upNext = MutableStateFlow<List<Track>>(emptyList())
    val upNext: StateFlow<List<Track>> = _upNext.asStateFlow()

    /** Gerade angetippter Titel – die Player-Seite öffnet sofort, während der Stream noch lädt. */
    private val _opening = MutableStateFlow<Track?>(null)
    val opening: StateFlow<Track?> = _opening.asStateFlow()

    private val _details = MutableStateFlow(DetailsState())
    val details: StateFlow<DetailsState> = _details.asStateFlow()

    private val _sleep = MutableStateFlow<SleepTimer?>(null)
    val sleep: StateFlow<SleepTimer?> = _sleep.asStateFlow()
    private var sleepJob: Job? = null

    private val known = HashMap<String, Track>()
    private val autoAdded = HashSet<String>()
    private val retried = HashSet<String>()
    private var playJob: Job? = null
    private var nextJob: Job? = null

    init {
        viewModelScope.launch {
            state.map { it.current?.mediaId }.distinctUntilChanged().collectLatest { onCurrentChanged(state.value.current) }
        }
        viewModelScope.launch {
            connection.errors.collect { error ->
                if (error == null) _messages.emit(msg("The player could not be started", "Der Player konnte nicht gestartet werden", "プレーヤーを起動できませんでした"))
                else retryCurrent(error.errorCodeName)
            }
        }
        // Einstellungen live auf den Player anwenden
        viewModelScope.launch {
            val c = runCatching { connection.await() }.getOrNull() ?: return@launch
            Settings.state.map { it.videoMode to it.maxVideoHeight }.distinctUntilChanged().collect { (video, height) ->
                c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !video)
                    .setMaxVideoSize(Int.MAX_VALUE, height)
                    .build()
            }
        }
        viewModelScope.launch {
            Settings.state.map { it.autoplay }.distinctUntilChanged().collect { on ->
                if (!on) connection.use(::dropAutoAdded) else ensureNext()
            }
        }
    }

    // ── Aktueller Titel ─────────────────────────────────────────────────────

    private suspend fun onCurrentChanged(entry: QueueEntry?) {
        if (entry != null && _sleep.value == SleepTimer.EndOfTrack && _details.value.key != null) {
            connection.use { it.pause() }
            _sleep.value = null
        }
        val track = entry?.toTrack()?.let { known[it.key] ?: it }
        if (track == null) {
            _details.value = DetailsState(key = entry?.mediaId)
            ensureNext()
            return
        }
        autoAdded.remove(track.key)
        History.add(track)
        _details.value = DetailsState(key = track.key, loading = true)
        val result = runCatching {
            when (track.source) {
                Source.YOUTUBE -> YouTubeSource.details(track.id)
                Source.NICONICO -> NicoSource.details(track.id)
            }
        }
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        result.getOrNull()?.related?.forEach { known[it.key] = it }
        _details.value = DetailsState(track.key, false, result.getOrNull(), result.exceptionOrNull()?.message)
        ensureNext()
    }

    /** Sorgt dafür, dass immer ein nächster Titel bereitliegt: erst Vorgemerktes, dann Autoplay. */
    private fun ensureNext() {
        nextJob?.cancel()
        nextJob = viewModelScope.launch {
            val c = runCatching { connection.await() }.getOrNull() ?: return@launch
            while (true) {
                if (c.mediaItemCount == 0 || c.currentMediaItemIndex < c.mediaItemCount - 1) return@launch
                val queued = _upNext.value.firstOrNull()
                val auto = queued == null
                val next = queued ?: autoplayCandidate(c) ?: return@launch
                val stream = try {
                    SearchRepository.resolve(next)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (queued != null) {
                        _upNext.update { it.drop(1) }
                        _messages.emit(msg("Skipped “${next.title}”: ", "„${next.title}“ übersprungen: ", "「${next.title}」をスキップ: ") + reason(e))
                    } else {
                        rejected += next.key
                    }
                    continue
                }
                known[next.key] = next
                if (auto) autoAdded += next.key else _upNext.update { l -> if (l.firstOrNull()?.key == next.key) l.drop(1) else l }
                val wasEnded = c.playbackState == Player.STATE_ENDED
                c.addMediaItem(MediaItems.from(next, stream))
                if (wasEnded && c.playWhenReady) c.seekToNextMediaItem()
                return@launch
            }
        }
    }

    private val rejected = HashSet<String>()

    private fun autoplayCandidate(c: MediaController): Track? {
        if (!Settings.value.autoplay || c.repeatMode != Player.REPEAT_MODE_OFF) return null
        if (_details.value.key != c.currentMediaItem?.mediaId) return null
        val queue = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }.toSet()
        val recent = History.items.value.take(25).map { it.key }.toSet()
        return _details.value.details?.related.orEmpty().firstOrNull {
            it.key !in queue && it.key !in recent && it.key !in rejected && !it.isShort && it.durationSec < 1800
        }
    }

    private fun dropAutoAdded(c: MediaController) {
        for (i in c.mediaItemCount - 1 downTo c.currentMediaItemIndex + 1) {
            if (c.getMediaItemAt(i).mediaId in autoAdded) {
                autoAdded -= c.getMediaItemAt(i).mediaId
                c.removeMediaItem(i)
            }
        }
    }

    /** Abgelaufener oder defekter Link: einmal frisch auflösen und an derselben Stelle weiterspielen. */
    private suspend fun retryCurrent(code: String) {
        val c = runCatching { connection.await() }.getOrNull() ?: return
        val index = c.currentMediaItemIndex
        val track = state.value.current?.toTrack()?.let { known[it.key] ?: it }
        if (track != null && retried.add(track.key)) {
            try {
                if (track.source == Source.YOUTUBE) YouTubeSource.invalidate(track.id)
                val position = c.currentPosition
                val item = MediaItems.from(track, SearchRepository.resolve(track))
                if (c.currentMediaItemIndex == index && c.currentMediaItem?.mediaId == track.key) {
                    c.replaceMediaItem(index, item)
                    c.seekTo(index, position)
                    c.prepare()
                    c.play()
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.emit(loadFailed(track, e))
                return
            }
        }
        _messages.emit(msg("Playback error: ", "Wiedergabefehler: ", "再生エラー: ") + code)
    }

    // ── Abspielen & Warteschlange ───────────────────────────────────────────

    /** Sofort abspielen – Vorgemerktes bleibt erhalten. */
    fun play(track: Track) {
        _opening.value = track
        if (state.value.current?.mediaId != track.key) pause()
        start(track)
    }

    /** Eine ganze Liste abspielen (Playlist, Ranking, Kanal …). */
    fun playAll(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val list = if (shuffle) tracks.shuffled() else tracks.drop(startIndex)
        connection.use { c ->
            if (c.mediaItemCount > c.currentMediaItemIndex + 1) c.removeMediaItems(c.currentMediaItemIndex + 1, c.mediaItemCount)
        }
        autoAdded.clear()
        _upNext.value = list.drop(1)
        _opening.value = list.first()
        pause()
        start(list.first(), skipBroken = true)
    }

    /** [skipBroken]: lässt sich der Titel nicht laden, geht es mit dem nächsten Vorgemerkten weiter. */
    private fun start(track: Track, skipBroken: Boolean = false) {
        known[track.key] = track
        playJob?.cancel()
        playJob = viewModelScope.launch {
            val ok = withResolving(track) { stream ->
                val c = connection.await()
                dropAutoAdded(c)
                val index = if (c.mediaItemCount == 0) 0 else c.currentMediaItemIndex + 1
                c.addMediaItem(index, MediaItems.from(track, stream))
                c.seekToDefaultPosition(index)
                c.start()
            }
            val next = _upNext.value.firstOrNull()
            if (!ok && skipBroken && next != null) {
                _upNext.update { it.drop(1) }
                _opening.value = next
                start(next, skipBroken = true)
            } else if (_opening.value?.key == track.key) _opening.value = null
        }
    }

    fun playNext(track: Track) {
        known[track.key] = track
        connection.use(::dropAutoAdded)
        _upNext.update { listOf(track) + it }
        afterQueued(track, msg("Plays next: ", "Als Nächstes: ", "次に再生: ") + track.title)
    }

    fun enqueue(track: Track) {
        known[track.key] = track
        connection.use(::dropAutoAdded)
        _upNext.update { it + track }
        afterQueued(track, msg("Added to queue", "Zur Warteschlange hinzugefügt", "キューに追加しました"))
    }

    private fun afterQueued(track: Track, message: String) {
        if (state.value.current == null) {
            _upNext.update { l -> l.filterNot { it.key == track.key } }
            start(track)
        } else {
            _messages.tryEmit(message)
            ensureNext()
        }
    }

    fun removeUpNext(index: Int) = _upNext.update { l -> l.filterIndexed { i, _ -> i != index } }

    fun playUpNext(index: Int) {
        val track = _upNext.value.getOrNull(index) ?: return
        _upNext.update { l -> l.filterIndexed { i, _ -> i != index } }
        start(track)
    }

    /** Heruntergeladene Datei abspielen (offline). */
    fun playLocal(entry: DownloadEntry) {
        viewModelScope.launch {
            val c = runCatching { connection.await() }.getOrNull() ?: return@launch
            val uri = Uri.parse(entry.uri)
            val item = MediaItem.Builder()
                .setMediaId("LOCAL:${entry.id}")
                .setUri(uri)
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(entry.track.title)
                        .setArtist(entry.track.artist)
                        .setArtworkUri(entry.track.thumbnail?.let(Uri::parse))
                        .build()
                )
                .build()
            dropAutoAdded(c)
            val index = if (c.mediaItemCount == 0) 0 else c.currentMediaItemIndex + 1
            c.addMediaItem(index, item)
            c.seekToDefaultPosition(index)
            c.start()
        }
    }

    // ── Bedienung ───────────────────────────────────────────────────────────

    fun toggleFavorite(track: Track) {
        val now = Favorites.toggle(track)
        _messages.tryEmit(
            if (now) msg("Liked – saved in your library", "Gefällt dir – in der Bibliothek gespeichert", "いいね！しました")
            else msg("Like removed", "„Gefällt mir“ entfernt", "いいね！を取り消しました")
        )
    }

    fun togglePlayPause() = connection.use { c ->
        when {
            c.isPlaying -> c.pause()
            c.playbackState == Player.STATE_ENDED -> {
                c.seekToDefaultPosition(c.currentMediaItemIndex)
                c.play()
            }
            else -> c.start()
        }
    }

    fun pause() = connection.use { it.pause() }

    fun next() {
        val c = state.value
        if (c.currentIndex < c.queue.lastIndex || c.repeatMode != Player.REPEAT_MODE_OFF) {
            connection.use { it.seekToNext() }
        } else {
            // Nächster Titel lädt noch: direkt auflösen und starten
            val next = _upNext.value.firstOrNull()
            if (next != null) playUpNext(0)
            else _details.value.details?.related?.firstOrNull { !it.isShort }?.let(::start)
        }
    }

    fun previous() = connection.use { it.seekToPrevious() }
    fun seekTo(positionMs: Long) = connection.use { it.seekTo(positionMs) }

    fun seekBy(deltaMs: Long) = connection.use { c ->
        val max = c.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        c.seekTo((c.currentPosition + deltaMs).coerceIn(0, max))
    }

    fun skipTo(index: Int) = connection.use { it.seekToDefaultPosition(index); it.start() }
    fun remove(index: Int) = connection.use { it.removeMediaItem(index) }
    fun setSpeed(speed: Float) = connection.use { it.setPlaybackSpeed(speed) }

    /** Player schließen (Mini-Player wegwischen). */
    fun close() {
        playJob?.cancel()
        nextJob?.cancel()
        _opening.value = null
        _upNext.value = emptyList()
        autoAdded.clear()
        setSleep(null)
        connection.use {
            it.stop()
            it.clearMediaItems()
        }
    }

    fun toggleShuffle() {
        if (!state.value.shuffle) _upNext.update { it.shuffled() }
        connection.use { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun setVideoMode(enabled: Boolean) = Settings.update { it.copy(videoMode = enabled) }

    fun cycleRepeat() {
        connection.use {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            if (it.repeatMode != Player.REPEAT_MODE_OFF) dropAutoAdded(it)
        }
        ensureNext()
    }

    fun setSleep(timer: SleepTimer?) {
        sleepJob?.cancel()
        _sleep.value = timer
        if (timer is SleepTimer.At) {
            sleepJob = viewModelScope.launch {
                delay((timer.epochMs - System.currentTimeMillis()).coerceAtLeast(0))
                connection.use { it.pause() }
                _sleep.value = null
            }
        }
    }

    private fun MediaController.start() {
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }

    private suspend fun withResolving(track: Track, action: suspend (com.fsosuke.montevideohub.data.ResolvedStream) -> Unit): Boolean {
        _resolving.update { it + track.key }
        try {
            retried -= track.key
            action(SearchRepository.resolve(track))
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MonteVideoHub", "Laden fehlgeschlagen: ${track.key}", e)
            _messages.emit(loadFailed(track, e))
            return false
        } finally {
            _resolving.update { it - track.key }
        }
    }

    private fun loadFailed(track: Track, e: Exception) =
        msg("Could not load “${track.title}”: ", "„${track.title}“ konnte nicht geladen werden: ", "「${track.title}」を読み込めません: ") + reason(e)

    private fun reason(e: Exception) =
        if (e is org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException) msg(
            "YouTube is blocking this network right now. Try again later or switch between Wi-Fi and mobile data",
            "YouTube sperrt dieses Netz gerade. Später erneut versuchen oder zwischen WLAN und Mobilfunk wechseln",
            "YouTubeがこのネットワークを一時的に制限しています。時間をおくか、Wi-Fiとモバイル通信を切り替えてください",
        ) else e.message ?: e.javaClass.simpleName

    override fun onCleared() = connection.release()
}
