package com.ambientintent.olymp.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.ambientintent.olymp.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
