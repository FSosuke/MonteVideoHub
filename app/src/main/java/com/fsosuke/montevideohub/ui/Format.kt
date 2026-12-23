package com.fsosuke.montevideohub.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(seconds: Long): String {
    if (seconds < 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%d:%02d", m, s)
}

fun formatMs(ms: Long): String = formatDuration(ms.coerceAtLeast(0) / 1000)

/** Kurzform wie in der YouTube-App: „1878万“ bzw. „18,8 Mio.“; leer, wenn unbekannt. */
fun formatCount(n: Long): String {
    if (n < 0) return ""
    fun d(v: Double, unit: String, locale: Locale) =
        (if (v < 10) String.format(locale, "%.1f", v).removeSuffix(".0").removeSuffix(",0") else v.toLong().toString()) + unit
    val asian = label("ja", Locale.getDefault().language, "de") == "ja"
    return when {
        asian -> when {
            n >= 100_000_000 -> d(n / 1e8, "億", Locale.US)
            n >= 10_000 -> d(n / 1e4, "万", Locale.US)
            else -> String.format(Locale.US, "%,d", n)
        }
        Locale.getDefault().language == "de" -> when {
            n >= 1_000_000 -> d(n / 1e6, " Mio.", Locale.GERMANY)
            else -> String.format(Locale.GERMANY, "%,d", n)
        }
        else -> when {
            n >= 1_000_000 -> d(n / 1e6, "M", Locale.US)
            n >= 1_000 -> d(n / 1e3, "K", Locale.US)
            else -> n.toString()
        }
    }
}

fun formatViews(n: Long): String = if (n < 0) "" else label("${formatCount(n)}回再生", "${formatCount(n)} views", "${formatCount(n)} Aufrufe")

/** „3時間前“, „2日前“ …; ab einer Woche als Datum. */
fun formatAge(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val s = ((System.currentTimeMillis() - epochMs) / 1000).coerceAtLeast(0)
    val min = (s / 60).coerceAtLeast(1)
    val h = s / 3600
    val d = s / 86_400
    return when {
        s < 3600 -> label("${min}分前", "$min min ago", "vor $min Min.")
        s < 86_400 -> label("${h}時間前", "$h h ago", "vor $h Std.")
        d < 7 -> label("${d}日前", "$d d ago", if (d == 1L) "vor 1 Tag" else "vor $d Tagen")
        else -> SimpleDateFormat(label("yyyy/MM/dd", "d MMM yyyy", "dd.MM.yyyy"), Locale.getDefault()).format(Date(epochMs))
    }
}

/** Unterzeile der Karten: Uploader · Aufrufe · Alter */
fun metaLine(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString("・")
