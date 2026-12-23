package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.player.CommentStyleOptions
import com.fsosuke.montevideohub.ui.theme.Mist
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.NicoUser
import com.fsosuke.montevideohub.data.Region
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

@Composable
fun SettingsScreen(
    settings: AppSettings,
    nicoUser: NicoUser?,
    nicoLoggedIn: Boolean,
    installedBuild: Int,
    contentPadding: PaddingValues,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onRegion: (Region) -> Unit,
    onNicoLogin: () -> Unit,
    onNicoLogout: () -> Unit,
    onChangeFolder: () -> Unit,
    onClearHistory: () -> Unit,
    onCheckUpdate: () -> Unit,
) {
    var askClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        PageBar(msg("Settings", "Einstellungen", "設定"))
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Group("niconico") {
                    if (nicoLoggedIn) {
                        val name = nicoUser?.nickname ?: "…"
                        Text(msg("Signed in as $name", "Angemeldet als $name", "$name さんでログイン中") + if (nicoUser?.premium == true) " · Premium" else "", color = Snow, modifier = Modifier.padding(top = 8.dp))
                        OutlinedButton(onClick = onNicoLogout, modifier = Modifier.padding(top = 8.dp)) { Text(msg("Sign out", "Abmelden", "ログアウト"), color = Snow) }
                    } else {
                        Hint(msg("Unlocks videos that need an account, and premium quality.", "Schaltet Videos frei, die ein Konto brauchen, und Premium-Qualität.", "ログインが必要な動画やプレミアム画質が見られます。"))
                        YellowButton(msg("Sign in", "Anmelden", "ログイン"), onNicoLogin)
                    }
                }
            }
            item {
                Group(msg("Playback", "Wiedergabe", "再生")) {
                    SwitchRow(msg("Show video", "Video anzeigen", "映像を表示"), msg("Off = audio only, saves data", "Aus = nur Ton, spart Daten", "オフにすると音声のみ（通信量を節約）"), settings.videoMode) { v -> onChange { it.copy(videoMode = v) } }
                    SwitchRow(msg("Autoplay", "Autoplay", "自動再生"), msg("Continue with a similar video", "Danach ein ähnliches Video spielen", "終わったら関連動画を続けて再生"), settings.autoplay) { v -> onChange { it.copy(autoplay = v) } }
                    SwitchRow(msg("Picture-in-picture", "Bild-im-Bild", "ピクチャーインピクチャー"), msg("Keep the video in a small window when you leave the app", "Video beim Verlassen der App im kleinen Fenster weiterzeigen", "アプリを離れても小さな画面で再生"), settings.pip) { v -> onChange { it.copy(pip = v) } }
                    SwitchRow("SponsorBlock", msg("Skips sponsors and non-music parts on YouTube", "Überspringt bei YouTube Werbung und Nicht-Musik-Teile", "YouTubeの宣伝や音楽以外の部分をスキップ"), settings.sponsorBlock) { v -> onChange { it.copy(sponsorBlock = v) } }
                    Label(msg("Maximum quality", "Maximale Qualität", "画質の上限"), top = 14.dp)
                    ChipRow(listOf(360, 480, 720, 1080), settings.maxVideoHeight, { "${it}p" }) { h -> onChange { it.copy(maxVideoHeight = h) } }
                }
            }
            item {
                Group(msg("niconico comments", "niconico-Kommentare", "コメント")) {
                    SwitchRow(msg("Show on the video", "Auf dem Video zeigen", "動画の上に表示"), msg("The flying comments (弾幕)", "Die fliegenden Kommentare (弾幕)", "弾幕を流します"), settings.commentsOn) { v -> onChange { it.copy(commentsOn = v) } }
                    Column(Modifier.padding(top = 14.dp)) { CommentStyleOptions(settings) }
                    NgWords(settings, onChange)
                }
            }
            item {
                Group(msg("Downloads", "Downloads", "ダウンロード")) {
                    Label(msg("Folder", "Ordner", "保存先"))
                    Text(DownloadsViewModel.folderLabel(settings.downloadTreeUri), color = Snow)
                    YellowButton(msg("Choose folder", "Ordner wählen", "フォルダーを選ぶ"), onChangeFolder)
                    SwitchRow(msg("Ask every time", "Jedes Mal fragen", "毎回たずねる"), msg("Choose the folder for each download", "Vor jedem Download den Ordner wählen", "ダウンロードのたびに保存先を選ぶ"), settings.askFolderEachTime) { v -> onChange { it.copy(askFolderEachTime = v) } }
                }
            }
            item {
                Group(msg("Language & content", "Sprache & Inhalte", "言語とコンテンツ")) {
                    SwitchRow(msg("Japanese labels", "Japanische Beschriftung", "日本語のラベル"), msg("niconico style. Off = your phone's language", "Im niconico-Stil. Aus = Sprache des Handys", "オフにすると端末の言語で表示"), settings.japaneseLabels) { v -> onChange { it.copy(japaneseLabels = v) } }
                    Label(msg("YouTube region", "YouTube-Region", "YouTubeの地域"), top = 14.dp)
                    ChipRow(Region.entries, settings.region, { it.label }, onRegion)
                    OutlinedButton(onClick = { askClear = true }, modifier = Modifier.padding(top = 14.dp)) { Text(msg("Clear watch history", "Verlauf löschen", "再生履歴を削除"), color = Snow) }
                    Hint(msg("Recommendations are worked out on your phone from your history and likes.", "Empfehlungen entstehen nur auf deinem Handy, aus Verlauf und Likes.", "おすすめは端末内の履歴といいね！だけから作られます。"))
                }
            }
            item {
                Group(msg("Updates", "Updates", "アップデート")) {
                    SwitchRow(msg("Check at start", "Beim Start prüfen", "起動時に確認"), msg("Installed: build $installedBuild", "Installiert: Build $installedBuild", "現在: ビルド $installedBuild"), settings.autoUpdateCheck) { v -> onChange { it.copy(autoUpdateCheck = v) } }
                    YellowButton(msg("Check now", "Jetzt prüfen", "今すぐ確認"), onCheckUpdate)
                }
            }
            item {
                Hint(
                    msg(
                        "MonteVideoHub is a private fan project in the colours of Montedio Yamagata. Font: Noto Sans JP (SIL OFL).",
                        "MonteVideoHub ist ein privates Fan-Projekt in den Farben von Montedio Yamagata. Schrift: Noto Sans JP (SIL OFL).",
                        "MonteVideoHub はモンテディオ山形カラーの個人ファンプロジェクトです。フォント: Noto Sans JP (SIL OFL)",
                    )
                )
            }
        }
    }
    if (askClear) AlertDialog(
        onDismissRequest = { askClear = false },
        containerColor = Navy800,
        title = { Text(msg("Clear watch history?", "Verlauf löschen?", "再生履歴を削除しますか？"), color = Snow, fontWeight = FontWeight.Black) },
        text = { Text(msg("Your recommendations start fresh too.", "Auch die Empfehlungen beginnen dann von vorn.", "おすすめもリセットされます。"), color = Mist) },
        confirmButton = { TextButton(onClick = { askClear = false; onClearHistory() }) { Text(msg("Clear", "Löschen", "削除"), color = MontedioYellow, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { askClear = false }) { Text(msg("Cancel", "Abbrechen", "キャンセル"), color = Snow) } },
    )
}

/** NG-Wörter wie bei niconico: Kommentare mit diesen Wörtern verschwinden. */
@Composable
private fun NgWords(settings: AppSettings, onChange: ((AppSettings) -> AppSettings) -> Unit) {
    var add by remember { mutableStateOf(false) }
    Label(msg("Hidden words (NG)", "Ausgeblendete Wörter (NG)", "NGワード"), top = 14.dp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        settings.ngWords.sorted().forEach { w ->
            Chip(w, false, { onChange { it.copy(ngWords = it.ngWords - w) } }, icon = Icons.Rounded.Close)
        }
        Chip(msg("Add word", "Wort hinzufügen", "追加"), true, { add = true }, icon = Icons.Rounded.Add)
    }
    if (add) NameDialog(msg("Hide comments with…", "Kommentare ausblenden mit …", "NGワードを追加"), "", { add = false }) { w -> onChange { it.copy(ngWords = it.ngWords + w.trim()) } }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Navy800.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = MontedioYellow, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Label(text: String, top: androidx.compose.ui.unit.Dp = 8.dp) {
    Text(text, fontWeight = FontWeight.Bold, color = Snow, modifier = Modifier.padding(top = top, bottom = 2.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun YellowButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = MontedioYellow, contentColor = Navy900),
        modifier = Modifier.padding(top = 8.dp),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Snow, fontWeight = FontWeight.Bold)
            Hint(subtitle)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Navy900,
                checkedTrackColor = MontedioYellow,
            ),
        )
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Navy900.copy(alpha = 0.6f),
                    labelColor = Snow,
                    selectedContainerColor = MontedioYellow,
                    selectedLabelColor = Navy900,
                ),
            )
        }
    }
}
