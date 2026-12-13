package com.hsc.notirelay

import android.app.Application
import com.hsc.notirelay.data.Store

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
    }
}
