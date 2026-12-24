package hu.sleepy.radio

import android.Manifest
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Android TV: amíg az app az előtérben van, ne kapcsoljon be a képernyővédő / ne aludjon el a kijelző
        if (isTelevision()) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val vm: RadioViewModel = viewModel()
            val theme by Store.theme.collectAsStateWithLifecycle()

            val weatherOn by Store.weatherEnabled.collectAsStateWithLifecycle()
            val city by Store.weatherCity.collectAsStateWithLifecycle()
            val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                vm.onLocationPermission(WeatherRepo.hasLocationPermission(this@MainActivity))
                vm.onStoragePermission(checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED)
            }
            LaunchedEffect(Unit) { vm.storageRequest.collect { permissions.launch(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)) } }

            // Értesítés (Android 13+) és durva helyzet (időjárás, ha nincs megadva város) – egyetlen kéréssel
            LaunchedEffect(weatherOn, city) {
                val need = buildList {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) add(Manifest.permission.POST_NOTIFICATIONS)
                    if (weatherOn && city.isBlank() && !WeatherRepo.hasLocationPermission(this@MainActivity))
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (need.isNotEmpty()) permissions.launch(need.toTypedArray())
            }

            // Android TV: dupla Vissza = a zene leáll és az app kilép (a Kezdőlap gomb a háttérben hagyja a lejátszást)
            var lastBack by remember { mutableLongStateOf(0L) }
            BackHandler(enabled = isTelevision()) {
                val now = SystemClock.elapsedRealtime()
                when {
                    vm.playingId.value == null -> finishAndRemoveTask()          // nincs mit leállítani: azonnal kilép
                    now - lastBack < 2500 -> { vm.stopPlayback(); finishAndRemoveTask() }
                    else -> {
                        lastBack = now
                        Toast.makeText(this@MainActivity, "Nyomd meg még egyszer a Vissza gombot: a zene leáll, az app kilép", Toast.LENGTH_LONG).show()
                    }
                }
            }

            RadioTheme(theme) { RadioScreen(vm) }
        }
    }
}
