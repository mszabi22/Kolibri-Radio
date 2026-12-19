package hu.sleepy.radio

import android.Manifest
import android.app.UiModeManager
import android.content.res.Configuration
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
    private fun isTv(): Boolean =
        getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: RadioViewModel = viewModel()
            val theme by Store.theme.collectAsStateWithLifecycle()

            val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            // Android TV: dupla Vissza = a zene leáll és az app kilép (a Kezdőlap gomb a háttérben hagyja a lejátszást)
            var lastBack by remember { mutableLongStateOf(0L) }
            BackHandler(enabled = isTv()) {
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
