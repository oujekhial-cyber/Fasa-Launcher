package com.fasa.launcher

import android.app.Application

class FasaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        scheduleWeather(this)
    }
}
