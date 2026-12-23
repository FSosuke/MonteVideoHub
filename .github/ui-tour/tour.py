"""Klickt sich per adb durch die App; jeder Schritt ergibt einen Screenshot in tour/."""
import os, re, subprocess, time

PKG = "com.fsosuke.montevideohub"
W, H = 1080, 2520
os.makedirs("tour", exist_ok=True)
log = open("tour/tour.txt", "w")
n = 0


def say(*a):
    print(*a, flush=True)
    print(*a, file=log, flush=True)


def adb(*a, binary=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=60)
    return r.stdout if binary else r.stdout.decode(errors="replace")


def sh(cmd):
    return adb("shell", cmd)


def shot(name):
    global n
    n += 1
    open(f"tour/{n:02d}-{name}.png", "wb").write(adb("exec-out", "screencap", "-p", binary=True))
    alive = bool(sh(f"pidof {PKG}").strip())
    say(f"{n:02d} {name} {'' if alive else '*** APP LÄUFT NICHT ***'}")
    if not alive:
        sh(f"am start -n {PKG}/.MainActivity")
        time.sleep(6)


def tap(x, y, wait=1.5):
    sh(f"input tap {int(x)} {int(y)}")
    time.sleep(wait)


def swipe(x1, y1, x2, y2, ms=250, wait=1.5):
    sh(f"input swipe {int(x1)} {int(y1)} {int(x2)} {int(y2)} {ms}")
    time.sleep(wait)


def nodes():
    sh("rm -f /sdcard/w.xml; uiautomator dump --compressed /sdcard/w.xml")
    x = sh("cat /sdcard/w.xml")
    out = []
    for m in re.finditer(r"<node [^>]*>", x):
        t = m.group(0)
        text = (re.search(r' text="([^"]*)"', t) or [0, ""])[1] or (re.search(r'content-desc="([^"]*)"', t) or [0, ""])[1]
        b = re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"', t)
        if text and b:
            x1, y1, x2, y2 = map(int, b.groups())
            out.append((text, (x1 + x2) // 2, (y1 + y2) // 2))
    return out


def tap_text(*texts, wait=2.0, exact=True, last=False):
    """Tippt auf das erste Element mit einem der Texte; bei laufendem Video ist der Dump nicht möglich."""
    for _ in range(2):
        found = [e for e in nodes() if any((e[0] == t) if exact else (t in e[0]) for t in texts)]
        if found:
            e = found[-1 if last else 0]
            tap(e[1], e[2], wait)
            return True
        time.sleep(1)
    say("   nicht gefunden:", texts)
    return False


def nav(i, wait=3.0):
    # untere Leiste: 5 gleich breite Reiter
    tap(W * (i + 0.5) / 5, NAV_Y, wait)


sh(f"wm size {W}x{H}; wm density 420; settings put system screen_off_timeout 1800000")
# „Pixel Launcher reagiert nicht“ & Co. würden sonst alles verdecken
sh("settings put global hide_error_dialogs 1")
sh("cmd overlay enable-exclusive com.android.internal.systemui.navbar.gestural")
adb("install", "-r", "-g", "app/build/outputs/apk/debug/app-debug.apk")
adb("logcat", "-c")
time.sleep(15)
say(sh(f"am start -W -n {PKG}/.MainActivity"))
NAV_Y = H - 63 - 74



def restart():
    """Jeder Abschnitt beginnt frisch, damit ein Hänger nicht die übrigen verdeckt."""
    sh(f"am force-stop {PKG}")
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(8)


def media(name):
    """Was meldet die Wiedergabe ans System? (PLAYING/BUFFERING + Position)"""
    d = sh("dumpsys media_session")
    m = re.search(PKG + r"[\s\S]*?state=PlaybackState \{state=(\w+)[^,]*, position=(\d+)", d)
    say(f"   Wiedergabe [{name}]:", f"{m.group(1)} bei {m.group(2)} ms" if m else "keine Sitzung")


def back(wait=1.5):
    sh("input keyevent 4")
    time.sleep(wait)


TOP = 150  # Kopfzeile: Suche bei x=882, Zahnrad bei x=1008


def home():
    restart()
    shot("home")
    swipe(540, 1900, 540, 700, wait=3)
    shot("home-shorts-regal")
    swipe(540, 1900, 540, 300, wait=3)
    shot("home-weiter")
    for _ in range(6):
        swipe(540, 2000, 540, 300, 120, 0.8)
    time.sleep(4)
    shot("home-endlos")


def ranking_player():
    restart()
    nav(2, 5)
    shot("ranking")
    tap_text("#歌ってみた", wait=5)
    shot("ranking-tag")
    # Platz 2 kann nur in Japan laufen: Fehler zeigen, danach Platz 1
    tap(500, 900, 5)
    shot("gesperrtes-video-oder-player")
    tap(500, 690, 12)
    shot("player-nico")
    media("nico")
    tap(540, 420, 0.4)
    shot("player-bedienung")
    time.sleep(4)
    swipe(540, 1900, 540, 900)
    shot("player-weiter-unten")
    swipe(540, 900, 540, 1900)
    sh("input tap 900 420; input tap 900 420")
    time.sleep(0.6)
    shot("player-doppeltipp")
    media("nach Doppeltipp")
    swipe(540, 420, 540, 2100, 300, 2)
    shot("mini-player")
    nav(4, 2)
    shot("mini-player-bibliothek")
    tap(500, NAV_Y - 155, 2)
    shot("player-wieder-gross")
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(4)
    shot("vollbild-quer")
    sh("settings put system user_rotation 0")
    time.sleep(4)
    shot("wieder-hochkant")
    sh("input keyevent 3")
    time.sleep(4)
    shot("bild-im-bild")
    media("im Hintergrund")
    sh(f"am start -n {PKG}/.MainActivity")
    time.sleep(3)
    shot("zurueck-in-app")
    tap(540, 420, 0.6)
    tap(540, 400, 1)  # Pause, danach ist die Oberfläche ruhig genug für die Textsuche
    if tap_text("コメント", exact=False, wait=3):
        shot("player-kommentare")


def shorts():
    restart()
    nav(1, 12)
    shot("shorts")
    for i in range(4):
        swipe(540, 1800, 540, 500, 180, 7)
        shot(f"shorts-{i + 2}")
    tap(540, 1200, 1.5)
    shot("shorts-pause")
    tap(620, 142, 14)
    shot("shorts-thema")


def search():
    restart()
    tap(882, TOP, 2)
    sh("input text miku")
    time.sleep(3)
    shot("suche-vorschlaege")
    sh("input keyevent 66")
    time.sleep(7)
    shot("suche-ergebnis")
    swipe(540, 1900, 540, 900, wait=2)
    shot("suche-weiter")
    swipe(540, 900, 540, 2100, wait=2)
    if tap_text("More", "その他", "Mehr", exact=False, wait=2):
        shot("menue")
        if tap_text("マイリストに追加", wait=2):
            shot("playlist-auswahl")
            back()
        if tap_text("More", "その他", "Mehr", exact=False, wait=2) and tap_text("チャンネルへ", wait=7):
            shot("kanal")
            back()
    tap(500, 700, 14)
    shot("player-aus-suche")
    media("aus Suche")


def rest():
    restart()
    nav(3, 3)
    shot("follow-leer")
    nav(4, 3)
    shot("bibliothek")
    tap(1008, TOP, 3)
    shot("einstellungen")
    for i in range(3):
        swipe(540, 1900, 540, 500)
        shot(f"einstellungen-{i + 2}")


try:
    for part in (home, ranking_player, shorts, search, rest):
        say("==", part.__name__)
        try:
            part()
        except Exception as e:  # nächster Abschnitt trotzdem
            say("   Abbruch:", repr(e))
finally:
    full = adb("logcat", "-d", "-v", "time")
    open("tour/logcat.txt", "w").write(full)
    crash = adb("logcat", "-b", "crash", "-d")
    open("tour/crash.txt", "w").write(crash)
    say("ABSTÜRZE:" if crash.strip() else "Keine Abstürze", crash[:3000])
