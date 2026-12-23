package com.downside.game

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

const val TAG = "DOWNSIDE"

class LaunchActivity : SpatialLaunchActivity()

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::downside)
    }
}

fun downside(scope: SpatialAppScope) = with(scope) { DefaultStage { Stage() } }
