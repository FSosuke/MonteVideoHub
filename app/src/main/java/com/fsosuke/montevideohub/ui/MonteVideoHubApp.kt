package com.fsosuke.montevideohub.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.History
import com.fsosuke.montevideohub.data.NicoAccount
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.download.DownloadState
import com.fsosuke.montevideohub.ui.components.LocalResolving
import com.fsosuke.montevideohub.ui.components.MontedioBackground
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.player.MiniPlayerHeight
import com.fsosuke.montevideohub.ui.player.PlayerSheet
import com.fsosuke.montevideohub.ui.player.rememberPlayerSheetState
import com.fsosuke.montevideohub.ui.shorts.ShortsScreen
import com.fsosuke.montevideohub.ui.shorts.ShortsViewModel
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy950
import com.fsosuke.montevideohub.ui.theme.Snow
import com.fsosuke.montevideohub.update.UpdateDialog
import com.fsosuke.montevideohub.update.UpdateViewModel
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

enum class Tab(val icon: ImageVector) {
    HOME(Icons.Rounded.Home), SHORTS(Icons.Rounded.Bolt), RANKING(Icons.Rounded.BarChart),
    FOLLOW(Icons.Rounded.Subscriptions), LIBRARY(Icons.Rounded.VideoLibrary);

    fun text() = when (this) {
        HOME -> label("ホーム", "Home", "Start")
        SHORTS -> label("ショート", "Shorts", "Shorts")
        RANKING -> label("ランキング", "Ranking", "Ranking")
        FOLLOW -> label("フォロー", "Following", "Abos")
        LIBRARY -> label("ライブラリ", "Library", "Bibliothek")
    }
}

private val NavHeight = 56.dp

@Composable
fun MonteVideoHubApp(
    /** läuft gerade als kleines Fenster (Bild-im-Bild) */
    pip: Boolean,
    /** meldet, ob beim Verlassen Bild-im-Bild starten soll und mit welchem Seitenverhältnis */
    onPipReady: (Boolean, Float) -> Unit,
    playerVm: PlayerViewModel = viewModel(),
    homeVm: HomeViewModel = viewModel(),
    shortsVm: ShortsViewModel = viewModel(),
    rankingVm: RankingViewModel = viewModel(),
    searchVm: SearchViewModel = viewModel(),
    subsVm: SubscriptionsViewModel = viewModel(),
    downloadsVm: DownloadsViewModel = viewModel(),
    updateVm: UpdateViewModel = viewModel(),
) {
    val player by playerVm.state.collectAsStateWithLifecycle()
    val exoPlayer by playerVm.player.collectAsStateWithLifecycle()
    val details by playerVm.details.collectAsStateWithLifecycle()
    val opening by playerVm.opening.collectAsStateWithLifecycle()
    val resolving by playerVm.resolving.collectAsStateWithLifecycle()
    val settings by Settings.state.collectAsStateWithLifecycle()
    val subscriptions by subsVm.subscriptions.collectAsStateWithLifecycle()
    val feed by subsVm.feed.collectAsStateWithLifecycle()
    val selectedSub by subsVm.selected.collectAsStateWithLifecycle()
    val channelSearch by subsVm.search.collectAsStateWithLifecycle()
    val tasks by downloadsVm.tasks.collectAsStateWithLifecycle()
    val entries by downloadsVm.entries.collectAsStateWithLifecycle()
    val update by updateVm.state.collectAsStateWithLifecycle()
    val nicoUser by NicoAccount.user.collectAsStateWithLifecycle()
    val history by History.items.collectAsStateWithLifecycle()
    val likes by Favorites.items.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val routes = remember { mutableStateListOf<Route>() }
    val sheet = rememberPlayerSheetState()
    val tabStates = rememberSaveableStateHolder()
    val homeList = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuFor by remember { mutableStateOf<Track?>(null) }
    var playlistFor by remember { mutableStateOf<Track?>(null) }
    var downloadFor by remember { mutableStateOf<Track?>(null) }
    var nicoLogin by rememberSaveable { mutableStateOf(false) }
    var channelSearchOpen by rememberSaveable { mutableStateOf(false) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subsVm.importFrom(it) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { downloadsVm.onFolderPicked(it) }
    LaunchedEffect(Unit) { downloadsVm.pickFolder.collect { folderPicker.launch(it) } }
    LaunchedEffect(Unit) {
        merge(playerVm.messages, updateVm.messages, downloadsVm.messages, subsVm.messages).collect { message ->
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(message, duration = if (message.length > 45) SnackbarDuration.Long else SnackbarDuration.Short) }
        }
    }

    val hasPlayer = player.current != null || opening != null
    // Nichts mehr zu zeigen (geschlossen oder Laden fehlgeschlagen): sonst bliebe das leere Blatt „offen“
    LaunchedEffect(hasPlayer) { if (!hasPlayer) sheet.collapse() }
    val showsVideo = hasPlayer && player.videoMode && player.hasVideo
    LaunchedEffect(showsVideo, player.isPlaying, player.videoAspect, settings.pip) {
        onPipReady(settings.pip && showsVideo && player.isPlaying, player.videoAspect)
    }

    fun open(route: Route) {
        if (route is Route.Search) {
            if (route.query != null) searchVm.submit(route.query, route.tag) else searchVm.reset()
            routes.removeAll { it is Route.Search }
        }
        if (routes.lastOrNull() != route) routes += route
        sheet.collapse()
    }
    fun back() {
        routes.removeLastOrNull()
    }

    val ui = remember {
        UiActions(
            toggleFollow = subsVm::toggle,
            pickPlaylist = { playlistFor = it },
            pickDownload = { downloadFor = it },
            open = ::open,
            back = ::back,
        )
    }
    val actions = remember {
        TrackActions(
            play = { t ->
                if (t.isShort) {
                    shortsVm.open(listOf(t), 0)
                    routes.clear()
                    tab = Tab.SHORTS
                    sheet.collapse()
                } else {
                    playerVm.play(t)
                    sheet.expand()
                }
            },
            menu = { menuFor = it },
            openChannel = { t -> t.toChannel()?.let { open(Route.Channel(it)) } },
            openShorts = { list, i ->
                shortsVm.open(list, i)
                routes.clear()
                tab = Tab.SHORTS
                sheet.collapse()
            },
        )
    }
    val playAll: (List<Track>, Int, Boolean) -> Unit = { list, index, shuffle ->
        if (list.isNotEmpty()) {
            playerVm.playAll(list, index, shuffle)
            sheet.expand()
        }
    }

    // Shorts und normales Video nie gleichzeitig
    val inShorts = tab == Tab.SHORTS && routes.isEmpty()
    LaunchedEffect(inShorts) { if (inShorts) playerVm.pause() }

    BackHandler(tab != Tab.HOME && !sheet.expanded) { tab = Tab.HOME }
    BackHandler(routes.isNotEmpty() && !sheet.expanded) { back() }

    // Sprache umgestellt → alles neu beschriften
    key(settings.japaneseLabels) {
        CompositionLocalProvider(LocalUi provides ui, LocalResolving provides resolving) {
            Box(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val systemBar = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
                val bottomBar = NavHeight + systemBar
                val miniVisible = hasPlayer && !inShorts
                val padding = PaddingValues(bottom = bottomBar + if (miniVisible) MiniPlayerHeight else 0.dp)

                if (!pip) {
                    MontedioBackground(dim = 0.93f)
                    val route = routes.lastOrNull()
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            if (targetState != null) (slideInHorizontally { it / 5 } + fadeIn()) togetherWith fadeOut()
                            else fadeIn() togetherWith (slideOutHorizontally { it / 5 } + fadeOut())
                        },
                        label = "route",
                    ) { r ->
                        when (r) {
                            null -> tabStates.SaveableStateProvider(tab) {
                                when (tab) {
                                    Tab.HOME -> HomeScreen(homeVm, homeList, actions, update.available != null, padding, updateVm::openDialog) {
                                        rankingVm.select(RankingTab.MUSIC)
                                        tab = Tab.RANKING
                                    }
                                    Tab.SHORTS -> ShortsScreen(shortsVm, actions, settings, visible = !sheet.expanded && menuFor == null && !nicoLogin, bottomPadding = bottomBar)
                                    Tab.RANKING -> RankingScreen(rankingVm, actions, padding) { playAll(it, 0, false) }
                                    Tab.FOLLOW -> FollowScreen(
                                        subscriptions, feed, selectedSub, actions, padding,
                                        onSelect = { subsVm.select(it) }, onRefresh = subsVm::refresh,
                                        onAddChannel = { channelSearchOpen = true }, onImport = launchImport(importPicker::launch),
                                    )
                                    Tab.LIBRARY -> LibraryScreen(actions, entries.size, tasks.any { it.state != DownloadState.FAILED }, nicoUser, padding)
                                }
                            }
                            is Route.Search -> SearchScreen(searchVm, actions, padding)
                            is Route.Channel -> ChannelScreen(r.channel, actions, padding) { playAll(it, 0, false) }
                            is Route.PlaylistPage -> PlaylistPage(r.id, actions, padding, playAll)
                            Route.Likes -> TrackListPage(
                                label("いいね！した動画", "Liked videos", "Gefällt mir"), likes,
                                msg("Tap the heart on a video to keep it here.", "Tippe bei einem Video auf das Herz, dann landet es hier.", "ハートを押した動画がここに並びます。"), actions, padding, playAll,
                            )
                            Route.HistoryPage -> TrackListPage(
                                label("再生履歴", "History", "Verlauf"), history,
                                msg("Videos you watch show up here.", "Hier erscheinen die Videos, die du ansiehst.", "再生した動画がここに表示されます。"), actions, padding, playAll,
                            )
                            Route.Downloads -> DownloadsScreen(
                                tasks, entries, settings.downloadTreeUri, padding,
                                onChangeFolder = downloadsVm::changeFolder,
                                onPlay = { playerVm.playLocal(it); sheet.expand() },
                                onDelete = downloadsVm::delete, onRetry = downloadsVm::retry, onCancel = downloadsVm::cancel,
                            )
                            Route.SettingsPage -> SettingsScreen(
                                settings = settings, nicoUser = nicoUser, nicoLoggedIn = nicoUser != null || NicoAccount.isLoggedIn,
                                installedBuild = updateVm.installedBuild, contentPadding = padding, onChange = Settings::update,
                                onRegion = { region ->
                                    Settings.update { it.copy(region = region) }
                                    NewPipe.setupLocalization(Localization(region.language, region.country), ContentCountry(region.country))
                                    homeVm.refresh()
                                },
                                onNicoLogin = { nicoLogin = true },
                                onNicoLogout = NicoAccount::logout,
                                onChangeFolder = downloadsVm::changeFolder,
                                onClearHistory = History::clear,
                                onCheckUpdate = { updateVm.check(manual = true) },
                            )
                        }
                    }
                }

                if (miniVisible) {
                    PlayerSheet(
                        sheet = sheet, state = player, player = exoPlayer, details = details, opening = opening, vm = playerVm,
                        settings = settings, bottomBar = bottomBar, pip = pip, actions = actions,
                        onTag = { open(Route.Search(it, tag = true)) },
                    )
                }

                // Über dem Mini-Player gezeichnet, gleitet beim Aufziehen nach unten weg
                if (!pip) {
                    NavBar(
                        selected = tab,
                        systemBar = systemBar,
                        badge = tasks.any { it.state != DownloadState.FAILED },
                        onSelect = { t ->
                            // Erneutes Tippen: Unterseiten schließen bzw. nach oben
                            if (t == tab && routes.isEmpty() && t == Tab.HOME) scope.launch { homeList.animateScrollToItem(0) }
                            routes.clear()
                            tab = t
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer {
                            translationY = if (miniVisible) sheet.position.value * size.height else 0f
                        },
                    )
                }

                if (!pip) SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = if (sheet.expanded && miniVisible) systemBar else padding.calculateBottomPadding()),
                )

                if (channelSearchOpen) ChannelSearchScreen(
                    channelSearch, subscriptions, subsVm::onSearchQuery, subsVm::searchChannels, subsVm::subscribe, subsVm::unsubscribe,
                ) { channelSearchOpen = false }

                if (nicoLogin) NicoLoginScreen(
                    onSessionFound = {
                        scope.launch {
                            val ok = NicoAccount.completeLogin()
                            nicoLogin = false
                            snackbar.showSnackbar(
                                if (ok) msg("Signed in to niconico", "Bei niconico angemeldet", "ニコニコにログインしました")
                                else msg("Sign-in failed – please try again", "Anmeldung fehlgeschlagen – bitte erneut versuchen", "ログインできませんでした。もう一度お試しください")
                            )
                        }
                    },
                    onClose = { nicoLogin = false },
                )
            }

            menuFor?.let { t -> TrackMenuSheet(t, playerVm) { menuFor = null } }
            playlistFor?.let { t -> PlaylistPickerSheet(t) { playlistFor = null } }
            downloadFor?.let { t -> DownloadPickerSheet({ downloadFor = null }) { format -> downloadsVm.request(t, format) } }
            if (update.showDialog && !pip) UpdateDialog(update, updateVm.installedBuild, updateVm::install, updateVm::dismiss)
        }
    }
}

private fun launchImport(launch: (Array<String>) -> Unit): () -> Unit = {
    launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/json", "application/octet-stream"))
}

@Composable
private fun NavBar(selected: Tab, systemBar: Dp, badge: Boolean, onSelect: (Tab) -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().background(Navy950).padding(bottom = systemBar).height(NavHeight)) {
        Tab.entries.forEach { t ->
            val on = t == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).selectable(on, role = Role.Tab) { onSelect(t) }.padding(top = 7.dp, bottom = 5.dp),
            ) {
                BadgedBox(badge = { if (badge && t == Tab.LIBRARY) Badge(containerColor = MontedioYellow) }) {
                    Icon(t.icon, null, tint = if (on) MontedioYellow else Snow, modifier = Modifier.size(25.dp))
                }
                Text(
                    t.text(), fontSize = 10.sp, lineHeight = 14.sp, maxLines = 1, color = if (on) MontedioYellow else Mist,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
