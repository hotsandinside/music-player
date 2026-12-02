package com.vanya.player

import android.app.Application
import com.vanya.player.data.Library
import com.vanya.player.playback.PlayerHolder

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Library.init(this)
        PlayerHolder.init(this)
    }
}
