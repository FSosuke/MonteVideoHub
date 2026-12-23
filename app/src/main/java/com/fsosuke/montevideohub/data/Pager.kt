package com.fsosuke.montevideohub.data

/** Eine Quelle, die Seite für Seite Titel liefert (für endloses Scrollen), mit Puffer für Reste. */
class TrackPager(private val load: suspend (page: Int) -> List<Track>) {
    private val buffer = ArrayDeque<Track>()
    private var page = 0
    private var ended = false

    val exhausted: Boolean get() = ended && buffer.isEmpty()

    /** Komplette nächste Seite (bzw. der Rest im Puffer); leere Liste = Ende. */
    suspend fun next(): List<Track> = take(Int.MAX_VALUE)

    /** Bis zu [n] Titel; lädt nur nach, wenn der Puffer leer ist. Bei Fehlern bleibt die Seite wiederholbar. */
    suspend fun take(n: Int): List<Track> {
        if (buffer.isEmpty() && !ended) {
            val items = load(page + 1)
            page++
            if (items.isEmpty()) ended = true else buffer.addAll(items)
        }
        return List(minOf(n, buffer.size)) { buffer.removeFirst() }
    }

    /** Quelle nach einem Fehler aufgeben (z. B. Kanal gelöscht). */
    fun abandon() {
        ended = true
        buffer.clear()
    }
}
