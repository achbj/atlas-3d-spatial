package com.achbj.atlas3d.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.achbj.atlas3d.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
