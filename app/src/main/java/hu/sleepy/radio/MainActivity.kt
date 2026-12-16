package hu.sleepy.radio

import android.Manifest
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: RadioViewModel = viewModel()
            val theme by Store.theme.collectAsStateWithLifecycle()

            val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
                vm.onConsentResult(it.resultCode == RESULT_OK)
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            LaunchedEffect(Unit) { vm.consentRequest.collect { consent.launch(it) } }

            RadioTheme(theme) { RadioScreen(vm) }
        }
    }
}
