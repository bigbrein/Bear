package com.bigbrein.bear

import android.app.Application

class BearApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Accounts.cleanUp(this)
        Store.init(this)
    }
}
