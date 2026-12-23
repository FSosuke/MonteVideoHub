# MonteVideoHub

Werbefreie Musik-App für Android (optimiert für das **Sony Xperia 5 V**), die
**YouTube / YouTube Music und niconico gleichzeitig durchsucht** – im Design von
**Montedio Yamagata** (山形一心 · 共に、頂へ).

## Funktionen

**Bedienung wie YouTube**
- 🏠 **Startseite** mit großen Karten, Themen-Chips und endlosem Feed. Er entsteht nur auf dem Gerät aus
  Abos, Verlauf und „Gefällt mir“ und mischt YouTube und niconico
- ⚡ **Shorts** – Hochkant-Feed zum Durchwischen: YouTube Shorts und kurze niconico-Clips (bis 60 s), mit Themen,
  Doppeltipp zum Liken
- 🎬 **Player** zum Herunterziehen (Mini-Player), Doppeltipp ±10 s, gedrückt halten = 2×, Zeitleiste mit
  Kommentar-Dichte, Tempo, Qualität, Schlaf-Timer, Autoplay, Vollbild auf 21:9
- 🪟 **Bild-im-Bild** beim Verlassen der App, **Hintergrundwiedergabe** mit Sperrbildschirm-Steuerung
- 🔎 **Suche** mit Live-Vorschlägen und Suchverlauf, Filter nach Quelle/Musik/Sortierung
- 👤 **Kanalseiten** (YouTube-Kanäle und niconico-Nutzer), **Abos ohne Konto** inkl. Takeout-/NewPipe-Import
- 📚 **Bibliothek**: Verlauf, „Gefällt mir“, „Später ansehen“, eigene Playlists, Downloads

**niconico**
- 💬 **Fliegende Kommentare (弾幕)** – Deckkraft, Größe und NG-Wörter einstellbar, dazu die Kommentarliste
- 📊 **Ranking** nach Genre, Zeitraum und den aktuell beliebten Tags
- 🏷️ **Tags** unter jedem Video führen zur exakten Tag-Suche
- 🔑 **niconico-Login** (offizielle Login-Seite) für Login-Videos & Premium-Qualität

**Außerdem**
- 🚫 Keine Werbung, ⏭️ **SponsorBlock** für YouTube
- ⬇️ **Downloads** als Audio (.m4a) oder Video (.mp4) in einen selbst gewählten Ordner
- 💙💛 **Montedio-Design** in Nachtblau und Gelb, Schrift **Noto Sans JP**
- 🔄 **In-App-Updates**

## Technik

| Bereich | Bibliothek |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3 |
| Player | AndroidX Media3 (ExoPlayer, HLS, MediaSessionService) |
| YouTube | [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), Shorts über InnerTube |
| niconico Suche | nvapi `v2/search/video` (wie die Suchseite) |
| niconico Wiedergabe | Gast-Watch-API v3 + „domand“-HLS (verschlüsselt, Cookie `domand_bid`) |
| Netzwerk / Bilder | OkHttp, Coil |

```
app/src/main/java/com/fsosuke/montevideohub/
├── data/        Quellen (YouTubeSource, YouTubeShorts, NicoSource), HomeFeed, Playlists, Verlauf, Einstellungen
├── playback/    PlaybackService, PlayerConnection, SponsorSkipper, MediaItems
├── download/    Downloads (Audio/Video) in den gewählten Ordner
└── ui/          Compose: Start, shorts/, player/, Suche, Kanal, Ranking, Abos, Bibliothek
```

## APK & Updates

Jeder Push baut über **GitHub Actions** eine signierte APK und veröffentlicht sie als
**GitHub-Release** (`b<Build-Nummer>`). Die App prüft beim Start die neueste Release und bietet
das Update direkt an (Download + Installation über den Android-Paketinstaller).

Erstinstallation: APK unter **Releases** herunterladen und installieren
(„Unbekannte Apps installieren“ erlauben). Danach kommen Updates in der App.

Die CI führt außerdem einen **Live-Check** aus (`LiveSourcesTest`): echte Suche + Stream-Abruf bei
YouTube und niconico. Ergebnis im Schritt „Live-Check“ des Actions-Laufs.

Commits mit `[preview]` im Text werden **nicht** veröffentlicht. Sie laufen nur durch die **UI-Tour**
(`.github/ui-tour/tour.py`): Die App startet im Emulator im Format des Xperia 5 V, wird durchgeklickt, und
Screenshots samt Absturz-Log liegen als Artefakt am Actions-Lauf.

Lokal: Android Studio (JDK 17) öffnen oder `./gradlew assembleDebug`.

### Signatur (einmalig einrichten)
Damit Updates über die installierte Version passen, braucht jede APK denselben Schlüssel.
Er liegt **nicht** im Repo, sondern in zwei Actions-Secrets
(*Settings → Secrets and variables → Actions → New repository secret*):

| Secret | Inhalt |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | Keystore (PKCS12, Alias `montevideohub`) als Base64 |
| `SIGNING_PASSWORD` | Passwort für Keystore und Schlüssel |

Ohne Secrets baut die CI weiter, signiert aber mit einem Wegwerf-Schlüssel und erstellt keine Release.

## Hinweise

- YouTube ändert regelmäßig seine Schnittstellen. Wenn die Wiedergabe bricht, zuerst die
  Version von `NewPipeExtractor` in `app/build.gradle.kts` aktualisieren.
- Manche niconico-Videos sind nur mit Login/Premium abspielbar.
- Schrift: Noto Sans JP, SIL Open Font License (`licenses/`). Die Überschriften der Vereinsseite
  nutzen „Avenir“ – kommerziell lizenziert, daher nicht enthalten.
- Privates Fan-Projekt – kein offizielles Produkt von Montedio Yamagata. Das Hintergrundbild
  und Vereinslogo gehören ihren Rechteinhabern; die App nicht im Play Store veröffentlichen.
