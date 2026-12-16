package hu.sleepy.radio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(vm: RadioViewModel) {
    val visible by vm.visible.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val genre by vm.genre.collectAsStateWithLifecycle()
    val onlyFavs by vm.onlyFavorites.collectAsStateWithLifecycle()
    val genres by vm.genres.collectAsStateWithLifecycle()
    val favorites by Store.favorites.collectAsStateWithLifecycle()
    val playingId by vm.playingId.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    val favIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("android.Radio", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Settings, "Beállítások") }
                },
            )
        },
        bottomBar = { if (playingId != null) MiniPlayer(vm) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                placeholder = { Text("Keresés név vagy műfaj szerint") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Filled.Close, "Törlés") }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            TabRow(selectedTabIndex = if (onlyFavs) 1 else 0) {
                Tab(selected = !onlyFavs, onClick = { vm.onlyFavorites.value = false }, text = { Text("Összes") })
                Tab(selected = onlyFavs, onClick = { vm.onlyFavorites.value = true }, text = { Text("Kedvencek (${favorites.size})") })
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                items(genres, key = { it }) { g ->
                    FilterChip(
                        selected = g == genre,
                        onClick = { vm.genre.value = if (g == genre) null else g },
                        label = { Text(Genres.label(g)) },
                    )
                }
            }

            when {
                loading && all.isEmpty() -> Centered { CircularProgressIndicator() }
                error != null && all.isEmpty() -> Centered {
                    Text(error ?: "", textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
                    Button(onClick = { vm.load(force = true) }, modifier = Modifier.padding(top = 12.dp)) { Text("Újrapróbálom") }
                }
                visible.isEmpty() -> Centered {
                    Text(
                        if (onlyFavs && favorites.isEmpty()) "Még nincs kedvenc adód.\nKoppints a szívre egy adó mellett."
                        else "Nincs találat ezekkel a szűrőkkel.",
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }
                else -> LazyColumn(contentPadding = PaddingValues(bottom = if (playingId == null) navBottom else 0.dp)) {
                    items(visible, key = { it.id }) { s ->
                        StationRow(
                            s = s, selected = s.id == playingId, favorite = s.id in favIds,
                            onPlay = { vm.play(s, visible) }, onFav = { Store.toggleFavorite(s) },
                        )
                    }
                }
            }
        }
    }

    if (showSettings) SettingsSheet(vm) { showSettings = false }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        content()
    }
}

@Composable
private fun StationRow(s: Station, selected: Boolean, favorite: Boolean, onPlay: () -> Unit, onFav: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onPlay),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
        ),
        leadingContent = { Logo(s) },
        headlineContent = {
            Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        },
        supportingContent = {
            val info = listOfNotNull(s.genreLabel.ifEmpty { null }, if (s.bitrate > 0) "${s.bitrate} kbps" else null)
            if (info.isNotEmpty()) Text(info.joinToString("  ·  "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = {
            IconButton(onClick = onFav) {
                Icon(
                    if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (favorite) "Eltávolítás a kedvencekből" else "Kedvencekhez",
                    tint = if (favorite) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        },
    )
}

@Composable
private fun Logo(s: Station) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Radio, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)   // alap, ha nincs / nem tölt be a logó
        if (s.logo != null) AsyncImage(model = s.logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun MiniPlayer(vm: RadioViewModel) {
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val buffering by vm.buffering.collectAsStateWithLifecycle()
    val name by vm.stationName.collectAsStateWithLifecycle()
    val title by vm.nowTitle.collectAsStateWithLifecycle()
    val multi by vm.hasPrevNext.collectAsStateWithLifecycle()

    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    if (buffering) "Csatlakozás…" else title ?: "Élő adás",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (multi) IconButton(onClick = vm::previous) { Icon(Icons.Filled.SkipPrevious, "Előző adó") }
            FilledIconButton(onClick = vm::toggle, modifier = Modifier.size(48.dp)) {
                if (buffering) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                else Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Szünet" else "Lejátszás")
            }
            if (multi) IconButton(onClick = vm::next) { Icon(Icons.Filled.SkipNext, "Következő adó") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(vm: RadioViewModel, onDismiss: () -> Unit) {
    val theme by Store.theme.collectAsStateWithLifecycle()
    val resume by Store.resumeOnStart.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFrom(uri)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Beállítások", style = MaterialTheme.typography.headlineSmall)

            Text("Téma", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Rendszer", "Világos", "Sötét").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = theme == i, onClick = { Store.setTheme(i) },
                        shape = SegmentedButtonDefaults.itemShape(i, 3),
                    ) { Text(label) }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Indításkor folytassa az utolsó adót", Modifier.weight(1f))
                Switch(checked = resume, onCheckedChange = { Store.setResume(it) })
            }

            HorizontalDivider()
            Text("Mentés fájlba (Android ↔ Linux)", style = MaterialTheme.typography.titleSmall)
            Text(
                "A fájl formátuma azonos az asztali verzióéval, így a kedvenceid a két eszköz között átvihetők.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("android-radio-settings.json") }) { Text("Mentés fájlba") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Betöltés fájlból") }
            }

            HorizontalDivider()
            OutlinedButton(onClick = { vm.load(force = true); onDismiss() }) { Text("Adólista frissítése") }
            Text(
                "Android Auto: csatlakoztasd a telefont az autóhoz, az android.Radio a médiaalkalmazások között jelenik meg.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showAbout = true }) { Text("Névjegy") }
            if (showAbout) AboutDialog { showAbout = false }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Bezárás") } },
        icon = {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(19.dp)).background(Color(0xFF101B33))) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
        },
        title = { Text("android.Radio", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "$version verzió", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Magyarországi online rádiók hallgatása: háttérben, Android Auto-val, kedvencekkel és műfaj szerinti szűréssel.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp),
                )
                AboutRow("Készítő") { LinkButton("mszabi22") { uri.openUri("https://github.com/mszabi22") } }
                AboutRow("Forráskód") { LinkButton("github.com/mszabi22/android.Radio") { uri.openUri("https://github.com/mszabi22/android.Radio") } }
                AboutRow("Hibabejelentés") { LinkButton("GitHub Issues") { uri.openUri("https://github.com/mszabi22/android.Radio/issues") } }
                AboutRow("Licenc") { LinkButton("GNU GPL v3.0") { uri.openUri("https://www.gnu.org/licenses/gpl-3.0.html") } }
                AboutRow("Adatforrás") { LinkButton("radio-browser.info") { uri.openUri("https://www.radio-browser.info") } }
                AboutRow("Felhasznált") {
                    Text("Media3 (ExoPlayer), Jetpack Compose, OkHttp, Coil (Apache 2.0)", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "Az adók logói és adásai a jogtulajdonosaiké. Az app nem gyűjt adatot és nem követ.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
    )
}

@Composable
private fun AboutRow(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun LinkButton(text: String, onClick: () -> Unit) {
    Text(
        text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 2.dp),
    )
}
