package com.scarlett.cloneapps

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PersistableBundle
import android.os.UserManager

/** Todo lo relacionado con el perfil de trabajo donde viven los clones. */
object Space {
    const val ACTION = "com.scarlett.cloneapps.REQUEST"
    const val OP = "op"
    const val PKG = "pkg"
    const val APKS = "apks"
    const val TOKEN = "token"
    const val INSTALLED = "installed"
    const val ERROR = "error"

    const val OP_LIST = "list"
    const val OP_CLONE = "clone"
    const val OP_LAUNCH = "launch"
    const val OP_REMOVE = "remove"
    const val OP_WIPE = "wipe"

    private val GOOGLE = listOf("com.google.android.gsf", "com.google.android.gms", "com.android.vending")

    fun admin(c: Context) = ComponentName(c, AdminReceiver::class.java)
    fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    fun isInsideProfile(c: Context) = dpm(c).isProfileOwnerApp(c.packageName)
    fun hasOtherProfiles(c: Context) = c.getSystemService(UserManager::class.java).userProfiles.size > 1

    private fun prefs(c: Context) = c.getSharedPreferences("space", Context.MODE_PRIVATE)
    fun token(c: Context): String? = prefs(c).getString(TOKEN, null)
    fun saveToken(c: Context, value: String) = prefs(c).edit().putString(TOKEN, value).apply()

    /** Intent apuntado al reenviador del sistema, para que ninguna otra app reciba el token. */
    fun request(c: Context, op: String): Intent? {
        val intent = Intent(ACTION)
        val forwarder = c.packageManager.queryIntentActivities(intent, 0)
            .firstOrNull { it.activityInfo.packageName == "android" } ?: return null
        intent.component = ComponentName(forwarder.activityInfo.packageName, forwarder.activityInfo.name)
        return intent.putExtra(OP, op).putExtra(TOKEN, token(c))
    }

    /** Se ejecuta dentro del perfil recién creado. */
    fun finishSetup(c: Context, provisioning: Intent?) {
        if (!isInsideProfile(c)) return
        @Suppress("DEPRECATION")
        provisioning
            ?.getParcelableExtra<PersistableBundle>(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE)
            ?.getString(TOKEN)?.let { saveToken(c, it) }

        val dpm = dpm(c)
        val admin = admin(c)
        dpm.setProfileName(admin, "Clones")
        dpm.setProfileEnabled(admin)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        dpm.clearCrossProfileIntentFilters(admin)
        val filter = IntentFilter(ACTION).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        dpm.addCrossProfileIntentFilter(admin, filter, DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED)
        // Servicios de Google en el espacio de clones, si el teléfono los tiene.
        GOOGLE.forEach { runCatching { dpm.enableSystemApp(admin, it) } }
    }
}
