package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.NicoSort
import com.fsosuke.montevideohub.data.SearchHistory
import com.fsosuke.montevideohub.data.SourceFilter
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.components.FeedCard
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.SectionHeader
import com.fsosuke.montevideohub.ui.components.ShortsShelf
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.NotoSansJp
import com.fsosuke.montevideohub.ui.theme.Snow
import kotlinx.coroutines.delay

fun sortLabel(s: NicoSort) = when (s) {
    NicoSort.HOT -> label("人気が高い順", "Popular", "Beliebt")
    NicoSort.NEW -> label("新しい順", "Newest", "Neueste")
    NicoSort.VIEWS -> label("再生数が多い順", "Most views", "Meiste Aufrufe")
    NicoSort.COMMENTS -> label("コメントが多い順", "Most comments", "Meiste Kommentare")
    NicoSort.LIKES -> label("いいね！が多い順", "Most likes", "Meiste Likes")
    NicoSort.MYLISTS -> label("マイリストが多い順", "Most mylists", "Meiste Mylists")
}

@Composable
fun SearchScreen(vm: SearchViewModel, actions: TrackActions, contentPadding: PaddingValues) {
    val state by vm.state.collectAsStateWithLifecycle()
    val results by vm.results.state.collectAsStateWithLifecycle()
    val history by SearchHistory.items.collectAsStateWithLifecycle()
    val ui = LocalUi.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(state.query, TextRange(state.query.length))) }
    LaunchedEffect(state.query) { if (field.text != state.query) field = TextFieldValue(state.query, TextRange(state.query.length)) }
    LaunchedEffect(Unit) { if (!state.submitted) runCatching { focus.requestFocus() } }
    // Fokus erst nach dem Loslassen der Eingabetaste abgeben: sonst landet er mit einer echten
    // Tastatur auf „Zurück“ und derselbe Tastendruck schließt die Suche wieder.
    LaunchedEffect(state.submitted) {
        if (state.submitted) {
            keyboard?.hide()
            delay(250)
            focusManager.clearFocus()
        }
    }
    fun go(q: String, tag: Boolean = false) {
        keyboard?.hide()
        vm.submit(q, tag)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(56.dp).padding(end = 12.dp)) {
            IconButton(onClick = ui.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, msg("Back", "Zurück", "戻る"), tint = Snow) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).height(42.dp).background(Navy700, RoundedCornerShape(21.dp)).padding(start = 16.dp, end = 4.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (field.text.isEmpty()) Text(label("キーワード・タグで検索", "Search YouTube and niconico", "YouTube und niconico durchsuchen"), color = Mist, fontSize = 15.sp, maxLines = 1)
                    BasicTextField(
                        value = field,
                        onValueChange = {
                            val changed = it.text != field.text
                            field = it
                            if (changed) vm.onQuery(it.text)
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Snow, fontSize = 15.sp, fontFamily = NotoSansJp),
                        cursorBrush = SolidColor(MontedioYellow),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { go(field.text) }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (field.text.isNotEmpty()) {
                    IconButton(onClick = { vm.onQuery(""); focus.requestFocus() }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.Close, msg("Clear", "Leeren", "クリア"), tint = Mist, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (!state.submitted) {
            LazyColumn(contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
                if (state.query.isBlank()) {
                    items(history, key = { "h_$it" }) { h ->
                        SuggestionRow(Icons.Rounded.History, h, onClick = { go(h) }, trailing = Icons.Rounded.Close, trailingText = msg("Remove", "Entfernen", "削除"), onTrailing = { SearchHistory.remove(h) })
                    }
                } else {
                    items(state.suggestions, key = { "s_$it" }) { s ->
                        SuggestionRow(Icons.Rounded.Search, s, onClick = { go(s) }, trailing = Icons.Rounded.NorthWest, trailingText = msg("Use as text", "In die Suche übernehmen", "検索欄に入力"), onTrailing = { vm.onQuery("$s ") })
                    }
                }
            }
            return@Column
        }

        Filters(state, vm)
        val list = rememberLazyListState()
        LoadMoreEffect(list, results, onLoadMore = vm.results::loadMore)
        LaunchedEffect(state.query, state.filter, state.sort, state.musicOnly) { list.scrollToItem(0) }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            results.items.forEachIndexed { i, t ->
                if (i == 2 && state.shorts.isNotEmpty()) {
                    item(key = "shorts_title") { SectionHeader(label("ショート", "Shorts", "Shorts"), Icons.Rounded.Bolt) }
                    item(key = "shorts") { ShortsShelf(state.shorts, actions) }
                }
                item(key = t.key) { FeedCard(t, actions) }
            }
            if (results.items.isEmpty() || results.loading || results.error != null) item(key = "status") {
                ListStatus(
                    results.loading, results.error,
                    if (results.ended) msg("No results for “${state.query}”", "Keine Treffer für „${state.query}“", "「${state.query}」に一致する動画はありません") else null,
                    vm.results::loadMore,
                )
            }
        }
    }
}

@Composable
private fun Filters(state: SearchUiState, vm: SearchViewModel) {
    var sortMenu by remember { mutableStateOf(false) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        SourceFilter.entries.forEach { f ->
            Chip(
                when (f) {
                    SourceFilter.ALL -> label("すべて", "All", "Alle")
                    SourceFilter.YOUTUBE -> "YouTube"
                    SourceFilter.NICONICO -> "ニコニコ"
                },
                state.filter == f, { vm.setFilter(f) },
            )
        }
        Chip(label("音楽のみ", "Music only", "Nur Musik"), state.musicOnly, { vm.setMusicOnly(!state.musicOnly) }, icon = Icons.Rounded.MusicNote)
        if (state.filter == SourceFilter.NICONICO) {
            Box {
                Chip(sortLabel(state.sort), state.sort != NicoSort.HOT, { sortMenu = true }, icon = Icons.Rounded.SwapVert)
                DropdownMenu(sortMenu, { sortMenu = false }) {
                    NicoSort.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(sortLabel(s), color = if (s == state.sort) MontedioYellow else Snow) }, onClick = { sortMenu = false; vm.setSort(s) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(icon: ImageVector, text: String, onClick: () -> Unit, trailing: ImageVector, trailingText: String, onTrailing: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 18.dp, end = 4.dp)) {
        Icon(icon, null, tint = Mist, modifier = Modifier.size(21.dp))
        Text(text, color = Snow, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 13.dp))
        IconButton(onClick = onTrailing) { Icon(trailing, trailingText, tint = Mist, modifier = Modifier.size(19.dp)) }
    }
}
