package hu.sleepy.radio

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RadioApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        // Módosítás után 3 mp-cel feltöltünk (több gyors változtatást egybe vonunk)
        Store.onLocalChange = {
            if (Store.syncEnabled.value) {
                pending?.cancel()
                pending = scope.launch {
                    delay(3000)
                    SyncManager.run(this@RadioApp, SyncManager.Mode.PUSH)
                }
            }
        }
    }
}
