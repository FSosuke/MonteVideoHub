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
sh("cmd overlay enable-exclusive com.android.internal.systemui.navbar.gestural")
adb("install", "-r", "-g", "app/build/outputs/apk/debug/app-debug.apk")
adb("logcat", "-c")
time.sleep(3)
say(sh(f"am start -W -n {PKG}/.MainActivity"))
NAV_Y = H - 63 - 74

try:
    time.sleep(9)
    shot("home")
    swipe(540, 1900, 540, 700)
    time.sleep(2)
    shot("home-shorts-shelf")
    swipe(540, 1900, 540, 500)
    swipe(540, 1900, 540, 500)
    time.sleep(2)
    shot("home-weiter")
    for _ in range(6):
        swipe(540, 2000, 540, 300, 120, 0.8)
    time.sleep(4)
    shot("home-endlos")

    nav(2, 5)
    shot("ranking")
    tap_text("歌ってみた", "#歌ってみた", wait=4)
    shot("ranking-tag")
    # ersten Rang öffnen -> niconico-Video
    tap(400, 1000, 9)
    shot("player-nico")
    tap(540, 420, 0.6)
    shot("player-controls")
    time.sleep(4)
    swipe(540, 1900, 540, 900)
    shot("player-body-weiter")
    swipe(540, 900, 540, 1900)
    # Doppeltipp = 10 s vor
    sh("input tap 900 420; input tap 900 420")
    time.sleep(1)
    shot("player-doppeltipp")
    if tap_text("コメント", exact=False, wait=3):
        shot("player-kommentare")
        sh("input keyevent 4")
        time.sleep(1)
    # nach unten ziehen -> Mini-Player
    swipe(540, 420, 540, 2100, 300, 2)
    shot("mini-player")
    tap(400, NAV_Y - 155, 2)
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
    sh(f"am start -n {PKG}/.MainActivity")
    time.sleep(3)
    shot("zurueck-in-app")
    sh("input keyevent 4")
    time.sleep(2)

    nav(1, 10)
    shot("shorts")
    swipe(540, 1800, 540, 500, 180, 7)
    shot("shorts-2")
    swipe(540, 1800, 540, 500, 180, 7)
    shot("shorts-3")
    tap(540, 1200, 1.5)
    shot("shorts-pause")

    nav(0, 2)
    tap_text("検索", "Search", wait=2)
    sh("input text miku")
    time.sleep(3)
    shot("suche-vorschlaege")
    sh("input keyevent 66")
    time.sleep(6)
    shot("suche-ergebnis")
    # ⋮-Menü und Kanalseite über das erste Ergebnis
    if tap_text("More", "Mehr", "その他", exact=False, wait=2):
        shot("menue")
        if tap_text("チャンネルへ", wait=6):
            shot("kanal")
            swipe(540, 1900, 540, 700)
            shot("kanal-weiter")
            sh("input keyevent 4")
            time.sleep(1)
    tap(500, 900, 12)
    shot("player-aus-suche")
    swipe(540, 420, 540, 2100, 300, 2)

    nav(3, 3)
    shot("follow-leer")
    nav(4, 3)
    shot("bibliothek")
    swipe(540, 1900, 540, 900)
    shot("bibliothek-weiter")
    swipe(540, 900, 540, 1900)
    if tap_text("Settings", "設定", wait=3):
        shot("einstellungen")
        for i in range(3):
            swipe(540, 1900, 540, 500)
            shot(f"einstellungen-{i + 2}")
    # Schwung-Test: Messwerte der Bildausgabe beim Scrollen
    sh("input keyevent 4")
    nav(0, 2)
    sh(f"dumpsys gfxinfo {PKG} reset")
    for _ in range(8):
        swipe(540, 2000, 540, 600, 150, 0.5)
    say(re.sub(r"(?s).*?(Total frames rendered.*?Number Slow issue draw[^\n]*).*", r"\1", sh(f"dumpsys gfxinfo {PKG}"))[:900])
finally:
    full = adb("logcat", "-d", "-v", "time")
    open("tour/logcat.txt", "w").write(full)
    crash = adb("logcat", "-b", "crash", "-d")
    open("tour/crash.txt", "w").write(crash)
    say("ABSTÜRZE:" if crash.strip() else "Keine Abstürze", crash[:3000])
