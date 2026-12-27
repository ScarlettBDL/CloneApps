package com.scarlett.cloneapps

import android.app.Application
import android.content.Context
import android.util.Log
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration

/** Inicia el motor. Corre en el proceso principal y en los procesos de cada clon. */
class App : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        runCatching {
            BlackBoxCore.get().closeCodeInit()
            BlackBoxCore.get().onBeforeMainApplicationAttach(this, base)
            BlackBoxCore.get().doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
                override fun isEnableDaemonService() = false
            })
            BlackBoxCore.get().onAfterMainApplicationAttach(this, base)
        }.onFailure { Log.e("CloneApps", "No se pudo iniciar el motor", it) }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { BlackBoxCore.get().doCreate() }
            .onFailure { Log.e("CloneApps", "No se pudo iniciar el motor", it) }
    }
}
