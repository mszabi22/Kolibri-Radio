package hu.sleepy.radio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Bedtime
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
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
    var showForecast by remember { mutableStateOf(false) }
    var editOrder by remember { mutableStateOf(false) }
    var showAlarm by remember { mutableStateOf(false) }
    val alarm by Store.alarm.collectAsStateWithLifecycle()
    val favIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tv = LocalContext.current.isTelevision()
    val weather by vm.weather.collectAsStateWithLifecycle()

    // ---- Android TV fókuszsorrend (lefelé): ébresztő, beállítások, fülek, sorrend, keresés, [kereső mező], műfajok, adók ----
    var searchOpen by remember { mutableStateOf(false) }
    val canEdit = onlyFavs && favorites.size > 1 && query.isBlank() && genre == null    // sorrend csak szűrő nélkül értelmes
    LaunchedEffect(canEdit) { if (!canEdit) editOrder = false }
    val frAlarm = remember { FocusRequester() }
    val frSettings = remember { FocusRequester() }
    val frTab = remember { FocusRequester() }          // Kedvencek fül
    val frTabAll = remember { FocusRequester() }       // Összes fül (a Kedvencekkel azonos lépcsőn)
    val frOrder = remember { FocusRequester() }
    val frSearchBtn = remember { FocusRequester() }
    val frSearchField = remember { FocusRequester() }
    val frChip = remember { FocusRequester() }
    val frRow = remember { FocusRequester() }
    val stops = buildList {
        add(frAlarm); add(frSettings); add(frTab)
        if (canEdit) add(frOrder)
        add(frSearchBtn)
        if (searchOpen) add(frSearchField)
        if (genres.isNotEmpty()) add(frChip)
        if (visible.isNotEmpty()) add(frRow)
    }
    fun nav(fr: FocusRequester): Modifier {
        val i = stops.indexOf(if (fr === frTabAll) frTab else fr)
        return Modifier.focusRequester(fr).focusProperties {
            up = stops.getOrNull(i - 1) ?: FocusRequester.Default
            down = stops.getOrNull(i + 1) ?: FocusRequester.Default
        }
    }

    Scaffold(
        topBar = {
            val buttons: @Composable () -> Unit = {
                IconButton(onClick = { showAlarm = true }, modifier = nav(frAlarm)) {
                    Icon(Icons.Filled.Alarm, "Ébresztő",
                        tint = if (alarm.enabled) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                }
                IconButton(onClick = { showSettings = true }, modifier = nav(frSettings)) { Icon(Icons.Filled.Settings, "Beállítások") }
            }
            if (tv) TvTopBar(weather, { showForecast = true }, buttons)
            else TopAppBar(
                title = { Text(APP_NAME, fontWeight = FontWeight.SemiBold) },
                actions = {
                    WeatherChip(weather, compact = true, onClick = { showForecast = true })
                    buttons()
                },
            )
        },
        bottomBar = { if (playingId != null) MiniPlayer(vm) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = if (onlyFavs) 0 else 1) {
                Tab(selected = onlyFavs, onClick = { vm.onlyFavorites.value = true }, modifier = nav(frTab), text = { Text("Kedvencek (${favorites.size})") })
                Tab(selected = !onlyFavs, onClick = { vm.onlyFavorites.value = false }, modifier = nav(frTabAll), text = { Text("Összes") })
            }

            // Sorrend és Keresés gombok; a kereső mező csak a Keresés gomb megnyomása után jelenik meg
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canEdit) {
                    TextButton(onClick = { editOrder = !editOrder }, modifier = nav(frOrder)) {
                        Icon(Icons.Filled.SwapVert, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editOrder) "Kész" else "Sorrend")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(
                    onClick = { searchOpen = !searchOpen; if (!searchOpen) vm.query.value = "" },
                    modifier = nav(frSearchBtn),
                ) {
                    Icon(Icons.Filled.Search, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (searchOpen) "Keresés bezárása" else "Keresés")
                }
            }
            if (searchOpen) {
                LaunchedEffect(Unit) { frSearchField.requestFocus() }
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
                    modifier = nav(frSearchField).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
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
                        modifier = if (g == genres.first()) nav(frChip) else Modifier,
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
                        val idx = visible.indexOf(s)
                        StationRow(
                            s = s, selected = s.id == playingId, favorite = s.id in favIds,
                            // TV-n a már kiválasztott adóra OK = szünet / folytatás (nem indul újra elölről)
                            onPlay = {
                                if (editOrder) Unit
                                else if (tv && s.id == playingId) vm.toggle() else vm.play(s, visible)
                            },
                            onFav = { Store.toggleFavorite(s) },
                            editMode = editOrder, canUp = idx > 0, canDown = idx < visible.size - 1,
                            onUp = { Store.moveFavorite(s.id, -1) }, onDown = { Store.moveFavorite(s.id, 1) },
                            modifier = if (idx == 0) nav(frRow) else Modifier,
                        )
                    }
                }
            }
        }
    }

    if (showSettings) SettingsSheet(vm) { showSettings = false }
    if (showForecast) ForecastSheet(vm) { showForecast = false }
    if (showAlarm) AlarmSheet(vm, all, favorites) { showAlarm = false }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        content()
    }
}

@Composable
private fun StationRow(
    s: Station, selected: Boolean, favorite: Boolean, onPlay: () -> Unit, onFav: () -> Unit,
    editMode: Boolean = false, canUp: Boolean = false, canDown: Boolean = false, onUp: () -> Unit = {}, onDown: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier.tvFocus(RoundedCornerShape(12.dp)).clickable(onClick = onPlay),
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
            if (editMode) {
                Row {
                    IconButton(onClick = onUp, enabled = canUp) { Icon(Icons.Filled.KeyboardArrowUp, "Feljebb") }
                    IconButton(onClick = onDown, enabled = canDown) { Icon(Icons.Filled.KeyboardArrowDown, "Lejjebb") }
                }
            } else {
                IconButton(onClick = onFav) {
                    Icon(
                        if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (favorite) "Eltávolítás a kedvencekből" else "Kedvencekhez",
                        tint = if (favorite) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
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
    val sleepEnds by SleepTimer.endsAt.collectAsStateWithLifecycle()
    var showSleep by remember { mutableStateOf(false) }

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
            IconButton(onClick = { showSleep = true }) {
                Icon(Icons.Filled.Bedtime, "Elalvás-időzítő",
                    tint = if (sleepEnds != null) MaterialTheme.colorScheme.primary else LocalContentColor.current)
            }
            if (multi) IconButton(onClick = vm::previous) { Icon(Icons.Filled.SkipPrevious, "Előző adó") }
            FilledIconButton(onClick = vm::toggle, modifier = Modifier.size(48.dp)) {
                if (buffering) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                else Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Szünet" else "Lejátszás")
            }
            if (multi) IconButton(onClick = vm::next) { Icon(Icons.Filled.SkipNext, "Következő adó") }
            if (showSleep) SleepDialog(vm) { showSleep = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(vm: RadioViewModel, onDismiss: () -> Unit) {
    val theme by Store.theme.collectAsStateWithLifecycle()
    val resume by Store.resumeOnStart.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val weatherOn by Store.weatherEnabled.collectAsStateWithLifecycle()
    val weatherCity by Store.weatherCity.collectAsStateWithLifecycle()
    val weatherState by vm.weather.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val updateState by vm.update.collectAsStateWithLifecycle()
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
            Text("Időjárás", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Helyi időjárás megjelenítése", Modifier.weight(1f))
                Switch(checked = weatherOn, onCheckedChange = { Store.setWeatherEnabled(it) })
            }
            if (weatherOn) {
                var cityText by remember(weatherCity) { mutableStateOf(weatherCity) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cityText, onValueChange = { cityText = it }, singleLine = true,
                        label = { Text("Város (üresen: a készülék helye)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { Store.setWeatherCity(cityText.trim()) }),
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { Store.setWeatherCity(cityText.trim()) }) { Text("OK") }
                }
                Text(
                    when (val w = weatherState) {
                        is WeatherState.Ok -> "Most: " + listOfNotNull(w.weather.place, "${w.weather.temp} °C", WeatherRepo.describe(w.weather.code).ifEmpty { null }).joinToString(", ")
                        WeatherState.Loading -> "Betöltés…"
                        is WeatherState.Unavailable -> w.reason
                        WeatherState.Off -> ""
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            Text("Alkalmazás frissítése", style = MaterialTheme.typography.titleSmall)
            Text(
                "Telepített verzió: ${Updater.installedVersion(ctx)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            when (val u = updateState) {
                UpdateState.Idle -> {}
                UpdateState.Checking -> Text("Keresés a GitHubon…", style = MaterialTheme.typography.bodyMedium)
                is UpdateState.UpToDate -> Text("A legfrissebb verziót használod (${u.version}).", color = MaterialTheme.colorScheme.primary)
                is UpdateState.Available -> {
                    Text("Új verzió érhető el: ${u.info.version}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    if (u.info.notes.isNotBlank()) {
                        Text(
                            u.info.notes.trim().take(600),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { vm.installUpdate(u.info) }) { Text("Letöltés és telepítés") }
                }
                is UpdateState.Downloading -> {
                    Text("Letöltés… ${u.percent}%", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { u.percent / 100f }, modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.NeedsCleanInstall -> {
                    Text(
                        "Az új verzió (${u.info.version}) más kulccsal van aláírva, ezért nem települhet a régi fölé. " +
                            "A gomb elmenti a Letöltések mappába az új APK-t és a beállításaidat (Kolibri-Radio-beallitasok.json), " +
                            "majd eltávolítja a jelenlegi verziót. Utána nyisd meg a letöltött APK-t a fájlkezelőben, és az új appban " +
                            "a Beállítások → Betöltés fájlból menüvel töltsd vissza a beállításokat.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { vm.cleanInstall(u) }) { Text("Eltávolítás és tiszta telepítés") }
                }
                UpdateState.Installing -> Text("A telepítő elindult, hagyd jóvá a telepítést.", style = MaterialTheme.typography.bodyMedium)
                is UpdateState.Error -> Text(u.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(
                onClick = { vm.checkUpdate() },
                enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
            ) { Text("Frissítések keresése") }

            HorizontalDivider()
            OutlinedButton(onClick = { vm.load(force = true); onDismiss() }) { Text("Adólista frissítése") }
            Text(
                "Android Auto: csatlakoztasd a telefont az autóhoz, a Kolibri Rádió a médiaalkalmazások között jelenik meg.",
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
        title = { Text(APP_NAME, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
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
                AboutRow("Forráskód") { LinkButton("github.com/mszabi22/Kolibri-Radio") { uri.openUri("https://github.com/mszabi22/Kolibri-Radio") } }
                AboutRow("Hibabejelentés") { LinkButton("GitHub Issues") { uri.openUri("https://github.com/mszabi22/Kolibri-Radio/issues") } }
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
        modifier = Modifier.tvFocus(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
    )
}

// ------------------------------------------------------------------ elalvás-időzítő

@Composable
private fun SleepDialog(vm: RadioViewModel, onDismiss: () -> Unit) {
    val endsAt by SleepTimer.endsAt.collectAsStateWithLifecycle()
    val now by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(1000) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Elalvás-időzítő") },
        text = {
            Column {
                val end = endsAt
                if (end != null) {
                    val left = ((end - now) / 1000).coerceAtLeast(0)
                    Text(
                        "Kikapcsol: %d:%02d múlva".format(left / 60, left % 60),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                } else {
                    Text("A zene a kiválasztott idő múlva lassan elhalkul és leáll.", modifier = Modifier.padding(bottom = 8.dp))
                }
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    Text(
                        "$m perc", style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().tvFocus().clickable { vm.startSleep(m); onDismiss() }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Bezárás") } },
        dismissButton = {
            if (endsAt != null) TextButton(onClick = { vm.cancelSleep(); onDismiss() }) { Text("Időzítő törlése") }
        },
    )
}

// ------------------------------------------------------------------ ébresztő

private val DAY_LABELS = listOf("H", "K", "Sze", "Cs", "P", "Szo", "V")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmSheet(vm: RadioViewModel, all: List<Station>, favorites: List<Station>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val alarm by Store.alarm.collectAsStateWithLifecycle()
    var pickTime by remember { mutableStateOf(false) }
    var pickStation by remember { mutableStateOf(false) }
    val canExact = AlarmScheduler.canSchedule(ctx)
    val next = AlarmScheduler.nextTrigger(alarm)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ébresztő", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Switch(
                    checked = alarm.enabled, enabled = alarm.station != null,
                    onCheckedChange = { vm.saveAlarm(alarm.copy(enabled = it)) },
                )
            }

            Text(
                "%02d:%02d".format(alarm.hour, alarm.minute),
                style = MaterialTheme.typography.displayMedium,
                color = if (alarm.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.tvFocus().clickable { pickTime = true }.padding(vertical = 4.dp),
            )

            Text("Napok (ha egy sincs kijelölve, egyszer szól)", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DAY_LABELS.forEachIndexed { i, label ->
                    val day = i + 1
                    val on = day in alarm.days
                    Box(
                        Modifier.size(40.dp).tvFocus(CircleShape).clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { vm.saveAlarm(alarm.copy(days = if (on) alarm.days - day else alarm.days + day)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Text("Csatorna", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { pickStation = true }, modifier = Modifier.fillMaxWidth()) {
                Text(alarm.station?.name ?: "Válassz csatornát", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (!canExact) {
                Text(
                    "A pontos ébresztéshez engedély kell az Android beállításaiban.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 31) ctx.startActivity(
                        Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                    )
                }) { Text("Engedély megadása") }
            } else if (next != null) {
                Text(
                    "Következő ébresztés: " + DateTimeFormatter.ofPattern("EEEE HH:mm", Locale("hu"))
                        .format(Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                "A hang egy perc alatt fokozatosan erősödik. Az ébresztő a médiahangerőn szól, ezért ellenőrizd, hogy " +
                    "az nincs lehalkítva. Az app működéséhez az akkumulátor-optimalizálás ne tiltsa le.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (pickTime) TimeDialog(alarm.hour, alarm.minute, onDismiss = { pickTime = false }) { h, m ->
        pickTime = false
        vm.saveAlarm(alarm.copy(hour = h, minute = m))
    }
    if (pickStation) StationPickerDialog(all, favorites, onDismiss = { pickStation = false }) { s ->
        pickStation = false
        vm.saveAlarm(alarm.copy(station = s))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
        text = { TimePicker(state = state) },
    )
}

@Composable
private fun StationPickerDialog(all: List<Station>, favorites: List<Station>, onDismiss: () -> Unit, onPick: (Station) -> Unit) {
    var q by remember { mutableStateOf("") }
    val favIds = remember(favorites) { favorites.map { it.id }.toSet() }
    val source = remember(all, favorites) { favorites + all.filter { it.id !in favIds } }
    val list = remember(q, source) {
        if (q.isBlank()) source else source.filter { it.name.contains(q.trim(), ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Csatorna választása") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
        text = {
            Column {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text("Keresés") }, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 340.dp).padding(top = 8.dp)) {
                    items(list, key = { it.id }) { s ->
                        ListItem(
                            modifier = Modifier.tvFocus().clickable { onPick(s) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = if (s.genreLabel.isNotEmpty()) {
                                { Text(s.genreLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            } else null,
                            leadingContent = if (s.id in favIds) {
                                { Icon(Icons.Filled.Favorite, null, tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                        )
                    }
                }
            }
        },
    )
}

// ------------------------------------------------------------------ óra (TV) és időjárás

/** Az app megjelenített neve. */
private const val APP_NAME = "Kolibri Rádió"

private val HU = Locale("hu")
private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", HU)
private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy. MMMM d., EEEE", HU)

/** Android TV felső sora: balra a név, középen a dátum és az idő, jobbra az időjárás és a gombok. */
@Composable
private fun TvTopBar(weather: WeatherState, onWeather: () -> Unit, buttons: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 32.dp, vertical = 12.dp)) {
        Text(
            APP_NAME, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Clock(Modifier.align(Alignment.Center))
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            WeatherChip(weather, compact = false, onClick = onWeather)
            buttons()
        }
    }
}

@Composable
private fun Clock(modifier: Modifier = Modifier) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(1000) }
    }
    val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(TIME_FMT.format(t), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(DATE_FMT.format(t), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun weatherIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Filled.WbSunny
    2 -> Icons.Filled.WbCloudy
    in 51..67, in 80..82 -> Icons.Filled.Umbrella
    in 71..77, 85, 86 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}

@Composable
private fun WeatherChip(state: WeatherState, compact: Boolean, onClick: () -> Unit = {}) {
    val w = (state as? WeatherState.Ok)?.weather ?: return
    val desc = WeatherRepo.describe(w.code)
    Row(
        Modifier.tvFocus(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            weatherIcon(w.code), listOfNotNull(w.place, desc.ifEmpty { null }).joinToString(", "),
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (compact) 20.dp else 30.dp),
        )
        Spacer(Modifier.width(6.dp))
        if (compact) {
            Text("${w.temp}°", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        } else {
            Column {
                Text("${w.temp} °C", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    listOfNotNull(w.place, desc.ifEmpty { null }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ időjárás-előrejelzés

private val DAY_FMT = DateTimeFormatter.ofPattern("EEEE, MMM d.", HU)
private val SHORT_FMT = DateTimeFormatter.ofPattern("MMM d.", HU)
private val HOUR_FMT = DateTimeFormatter.ofPattern("HH:mm", HU)

private fun deg(v: Double?): String = if (v == null) "–" else "${Math.round(v)}°"
private fun mm(v: Double?, digits: Int = 1): String = if (v == null) "–" else "%.${digits}f".format(HU, v) + " mm"
private fun rainText(precip: Double?, prob: Int?): String = mm(precip) + (if (prob != null) " · $prob%" else "")

/** Előrejelzés: Ma (óránként), 3 nap, 1 hét (naponta), 30 nap (hetente). A hőmérséklet-jelzésre koppintva nyílik. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForecastSheet(vm: RadioViewModel, onDismiss: () -> Unit) {
    val state by vm.forecast.collectAsStateWithLifecycle()
    var range by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { vm.loadForecast() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Időjárás-előrejelzés", style = MaterialTheme.typography.headlineSmall)
            when (val s = state) {
                ForecastState.Idle, ForecastState.Loading -> {
                    Text("Betöltés…", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                is ForecastState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
                is ForecastState.Ok -> ForecastContent(s.forecast, range) { range = it }
            }
        }
    }
}

@Composable
private fun ForecastContent(f: Forecast, range: Int, onRange: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Ma", "3 nap", "1 hét", "30 nap").forEachIndexed { i, label ->
            SegmentedButton(
                selected = range == i, onClick = { onRange(i) },
                shape = SegmentedButtonDefaults.itemShape(i, 4),
            ) { Text(label, maxLines = 1) }
        }
    }
    if (!f.place.isNullOrBlank()) {
        Text(f.place, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    when (range) {
        0 -> TodayView(f)
        1 -> f.days.take(3).forEach { DayRow(it) }
        2 -> f.days.take(7).forEach { DayRow(it) }
        else -> OutlookView(f)
    }
}

@Composable
private fun TodayView(f: Forecast) {
    val today = f.days.firstOrNull()
    if (today != null) {
        Text(
            "${deg(today.tMax)} / ${deg(today.tMin)}  ·  ${WeatherRepo.describe(today.code)}",
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        )
        Text(
            "Csapadék ${rainText(today.precip, today.prob)} · szél ${today.wind?.let { Math.round(it) } ?: "–"} km/h",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // A hely időzónája szerinti "most" (nem a készülékéé)
    val now = LocalDateTime.now(ZoneOffset.ofTotalSeconds(f.utcOffsetSeconds)).truncatedTo(ChronoUnit.HOURS)
    val start = f.hours.indexOfFirst { !it.time.isBefore(now) }.let { if (it < 0) 0 else it }
    f.hours.drop(start).filterIndexed { i, _ -> i % 3 == 0 }.take(9).forEach { h ->
        FocusRow {
            Text(HOUR_FMT.format(h.time), Modifier.width(64.dp))
            Icon(weatherIcon(h.code), WeatherRepo.describe(h.code), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(deg(h.temp), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(h.prob?.let { "$it%" } ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text("A következő 24 óra, 3 órás lépésekben.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DayRow(d: DayForecast) {
    FocusRow {
        Text(DAY_FMT.format(d.date), Modifier.weight(1f))
        Icon(weatherIcon(d.code), WeatherRepo.describe(d.code), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text("${deg(d.tMax)} / ${deg(d.tMin)}", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(78.dp))
        Text(rainText(d.precip, d.prob), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
    }
}

@Composable
private fun OutlookView(f: Forecast) {
    f.weeks.forEach { w ->
        FocusRow {
            Text("${SHORT_FMT.format(w.from)} – ${SHORT_FMT.format(w.to)}", Modifier.weight(1f))
            Text("≈ ${deg(w.tMax)} / ${deg(w.tMin)}", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(10.dp))
            Text("≈ ${mm(w.precip, 0)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
    Text(
        if (f.longRange)
            "Hosszú távú kilátás (ECMWF EC46): heti átlagos legmagasabb/legalacsonyabb hőmérséklet és csapadékösszeg. " +
                "Egy-két hét után csak a tendenciát jelzi, nem pontos napi előrejelzés."
        else
            "A hosszú távú kilátás most nem érhető el, ezért a 16 napos előrejelzésből készült heti összesítés látszik.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Fókuszálható sor: távirányítóval a lefelé léptetés végiggörgeti a lapot. */
@Composable
private fun FocusRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().tvFocus(RoundedCornerShape(10.dp)).focusable().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
