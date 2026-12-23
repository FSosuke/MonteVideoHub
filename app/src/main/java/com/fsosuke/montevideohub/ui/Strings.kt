package com.fsosuke.montevideohub.ui

import com.fsosuke.montevideohub.data.Settings
import java.util.Locale

/** Hinweise und Erklärungen: immer in der Sprache des Handys (Deutsch, Japanisch, sonst Englisch). */
fun msg(en: String, de: String, ja: String = en): String = when (Locale.getDefault().language) {
    "de" -> de
    "ja" -> ja
    else -> en
}

/** Beschriftungen im niconico-Stil: Japanisch, oder in Handysprache (Einstellung „Japanische Beschriftung“). */
fun label(ja: String, en: String, de: String): String =
    if (Settings.value.japaneseLabels) ja else msg(en, de, ja)
