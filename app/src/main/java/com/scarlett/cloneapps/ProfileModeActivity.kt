package com.scarlett.cloneapps

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.PersistableBundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.util.UUID

class ProfileModeActivity : Activity() {
    private class App(val info: ResolveInfo, val label: String) {
        val pkg: String get() = info.activityInfo.packageName
    }

    private var apps = listOf<App>()
    private var shown = listOf<App>()
    private var clones = setOf<String>()
    private var query = ""
    private var busy = false
    private val adapter = AppsAdapter()

    override fun onResume() {
        super.onResume()
        when {
            Space.isInsideProfile(this) -> showInsideProfile()
            Space.request(this, Space.OP_LIST) != null -> showApps()
            else -> showSetup()
        }
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String) = TextView(this).apply { text = value; textSize = 16f }
    private fun button(value: String, action: () -> Unit) =
        Button(this).apply { text = value; setOnClickListener { action() } }

    private fun showSetup() {
        val root = column()
        root.addView(text("Para clonar apps hay que crear el espacio de clones (un perfil de trabajo de Android). Se hace una sola vez."))
        root.addView(button("Crear espacio de clones") { createSpace() })
        if (Space.hasOtherProfiles(this)) {
            root.addView(text("Ojo: ya hay otro perfil en el teléfono. Si es un perfil de trabajo de otra app, hay que borrarlo antes."))
        }
        setContentView(root)
    }

    private fun showInsideProfile() {
        Space.finishSetup(this, null)
        val root = column()
        root.addView(text("Este es el espacio de clones. Manejalos desde CloneApps en tu perfil personal (el icono sin maletín)."))
        setContentView(root)
    }

    private fun createSpace() {
        val action = DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE
        if (!Space.dpm(this).isProvisioningAllowed(action)) {
            toast("Android no permite crear el perfil: ya hay otro o el teléfono no lo soporta")
            return
        }
        val token = Space.token(this) ?: UUID.randomUUID().toString().also { Space.saveToken(this, it) }
        val extras = PersistableBundle().apply { putString(Space.TOKEN, token) }
        val intent = Intent(action)
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, Space.admin(this))
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE, extras)
        try {
            startActivityForResult(intent, SETUP)
        } catch (e: android.content.ActivityNotFoundException) {
            toast("Este teléfono no soporta perfiles de trabajo")
        }
    }

    private fun showApps() {
        if (apps.isEmpty()) {
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            apps = packageManager.queryIntentActivities(launcher, 0)
                .filter { it.activityInfo.packageName != packageName }
                .distinctBy { it.activityInfo.packageName }
                .map { App(it, it.loadLabel(packageManager).toString()) }
                .sortedBy { it.label.lowercase() }
        }
        val root = column()
        val search = EditText(this).apply { hint = "Buscar app"; setSingleLine(); setText(query) }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { query = s.toString(); filter() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        val list = ListView(this)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> onPick(shown[position]) }
        root.addView(search)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(button("Borrar espacio de clones") {
            confirm("Se borran TODOS los clones y sus datos.") { send(Space.OP_WIPE) }
        })
        setContentView(root)
        filter()
        if (!busy) send(Space.OP_LIST)
    }

    private fun filter() {
        shown = apps.filter { it.label.contains(query, ignoreCase = true) }
            .sortedByDescending { it.pkg in clones }
        adapter.notifyDataSetChanged()
    }

    private fun onPick(app: App) {
        if (busy) return
        if (app.pkg !in clones) {
            confirm("¿Clonar ${app.label}?") {
                val info = app.info.activityInfo.applicationInfo
                val apks = arrayOf(info.sourceDir) + info.splitSourceDirs.orEmpty()
                send(Space.OP_CLONE, app.pkg, apks)
            }
        } else {
            AlertDialog.Builder(this).setTitle(app.label)
                .setItems(arrayOf("Abrir clon", "Borrar clon")) { _, which ->
                    if (which == 0) send(Space.OP_LAUNCH, app.pkg)
                    else confirm("Se borran los datos del clon.") { send(Space.OP_REMOVE, app.pkg) }
                }.show()
        }
    }

    private fun send(op: String, pkg: String? = null, apks: Array<String>? = null) {
        val intent = Space.request(this, op) ?: return showSetup()
        intent.putExtra(Space.PKG, pkg).putExtra(Space.APKS, apks)
        busy = true
        startActivityForResult(intent, REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST) return
        busy = false
        data?.getStringExtra(Space.ERROR)?.let { toast(it) }
        data?.getStringArrayListExtra(Space.INSTALLED)?.let { clones = it.toSet(); filter() }
    }

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Sí") { _, _ -> action() }
            .setNegativeButton("No", null).show()
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()

    private inner class AppsAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView as? LinearLayout ?: LinearLayout(this@ProfileModeActivity).apply {
                setPadding(0, dp(8), 0, dp(8))
                gravity = android.view.Gravity.CENTER_VERTICAL
                addView(ImageView(context), LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(TextView(context).apply { textSize = 16f; setPadding(dp(12), 0, 0, 0) })
            }
            val app = shown[position]
            (row.getChildAt(0) as ImageView).setImageDrawable(app.info.loadIcon(packageManager))
            (row.getChildAt(1) as TextView).text =
                if (app.pkg in clones) "${app.label}\n✓ En el espacio de clones" else app.label
            return row
        }
    }

    private companion object {
        const val SETUP = 1
        const val REQUEST = 2
    }
}
