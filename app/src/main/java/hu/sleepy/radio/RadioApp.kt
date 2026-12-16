package hu.sleepy.radio

import android.app.Application

class RadioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
    }
}
