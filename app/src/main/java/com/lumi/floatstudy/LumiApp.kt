package com.lumi.floatstudy

import android.app.Application
import com.lumi.floatstudy.core.StudyEngine

class LumiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StudyEngine.init(this)
    }
}
