package com.scarlett.cloneapps

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import java.io.File

/** Corre dentro del perfil de clones y ejecuta lo que pide el perfil personal. */
class ProfileActivity : Activity() {
    private val statusAction = "com.scarlett.cloneapps.INSTALL_STATUS"
    private var receiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = Space.token(this)
        if (!Space.isInsideProfile(this) || token == null || intent.getStringExtra(Space.TOKEN) != token) {
            return done("Pedido no autorizado")
        }
        val pkg = intent.getStringExtra(Space.PKG).orEmpty()
        try {
            when (intent.getStringExtra(Space.OP)) {
                Space.OP_LIST -> done()
                Space.OP_CLONE -> clone(pkg, intent.getStringArrayExtra(Space.APKS)?.map { it }?.toTypedArray() ?: emptyArray())
                Space.OP_LAUNCH -> {
                    val launch = packageManager.getLaunchIntentForPackage(pkg)
                        ?: return done("Esa app no tiene pantalla para abrir")
                    startActivity(launch)
                    done()
                }
                Space.OP_REMOVE -> remove(pkg)
                Space.OP_WIPE -> {
                    Space.dpm(this).wipeData(0)
                    done()
                }
                else -> done("Operación desconocida")
            }
        } catch (e: Exception) {
            done(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun isSystem(pkg: String) = try {
        packageManager.getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .flags and ApplicationInfo.FLAG_SYSTEM != 0
    } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
        false
    }

    private fun clone(pkg: String, apks: Array<String>) {
        if (isSystem(pkg)) {
            Space.dpm(this).enableSystemApp(Space.admin(this), pkg)
            Space.dpm(this).setApplicationHidden(Space.admin(this), pkg, false)
            return done()
        }
        Toast.makeText(this, "Clonando…", Toast.LENGTH_LONG).show()
        val sender = listenForStatus()
        Thread {
            try {
                val installer = packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(pkg)
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    apks.forEachIndexed { i, path ->
                        val file = File(path)
                        session.openWrite("$i.apk", 0, file.length()).use { out ->
                            file.inputStream().use { it.copyTo(out, 1 shl 20) }
                            session.fsync(out)
                        }
                    }
                    session.commit(sender)
                }
            } catch (e: Exception) {
                runOnUiThread { done("No se pudo clonar: ${e.message}") }
            }
        }.start()
    }

    private fun remove(pkg: String) {
        if (isSystem(pkg)) {
            Space.dpm(this).setApplicationHidden(Space.admin(this), pkg, true)
            return done()
        }
        packageManager.packageInstaller.uninstall(pkg, listenForStatus())
    }

    private fun listenForStatus(): android.content.IntentSender {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, result: Intent) {
                when (result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION")
                        result.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { startActivity(it) }
                    }
                    PackageInstaller.STATUS_SUCCESS -> done()
                    else -> done(result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Falló la operación")
                }
            }
        }
        receiver = r
        val filter = IntentFilter(statusAction)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(r, filter)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(this, 0, Intent(statusAction).setPackage(packageName), flags).intentSender
    }

    private fun installed(): ArrayList<String> = ArrayList(
        packageManager.getInstalledApplications(0)
            .map { it.packageName }
            .filter { it != packageName && packageManager.getLaunchIntentForPackage(it) != null }
    )

    private fun done(error: String? = null) {
        val data = Intent().putExtra(Space.ERROR, error)
        if (error != "Pedido no autorizado") data.putStringArrayListExtra(Space.INSTALLED, installed())
        setResult(RESULT_OK, data)
        finish()
    }

    override fun onDestroy() {
        receiver?.let { unregisterReceiver(it) }
        super.onDestroy()
    }
}
