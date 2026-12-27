package com.scarlett.cloneapps

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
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
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private class App(val info: ResolveInfo, val label: String) {
        val pkg: String get() = info.activityInfo.packageName
    }

    private val worker = Executors.newSingleThreadExecutor()
    private var apps = listOf<App>()
    private var shown = listOf<App>()
    private var clones = mapOf<String, List<Int>>()
    private var query = ""
    private var busy = false
    private val adapter = AppsAdapter()
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dentro de un perfil de trabajo solo tiene sentido el otro modo.
        if (Space.isInsideProfile(this)) {
            startActivity(Intent(this, ProfileModeActivity::class.java))
            finish()
            return
        }
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(launcher, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { App(it, it.loadLabel(packageManager).toString()) }
            .sortedBy { it.label.lowercase() }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val search = EditText(this).apply { hint = "Buscar app"; setSingleLine() }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { query = s.toString(); filter() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        status = TextView(this)
        val list = ListView(this)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> onPick(shown[position]) }
        root.addView(search)
        root.addView(status)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Button(this).apply {
            text = "Modo perfil de trabajo (alternativo)"
            setOnClickListener { startActivity(Intent(context, ProfileModeActivity::class.java)) }
        })
        setContentView(root)
        filter()
        run("Cargando clones…") { null }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    /** Ejecuta en segundo plano y después refresca la lista de clones. */
    private fun run(message: String, task: () -> String?) {
        if (busy) return
        busy = true
        status.text = message
        worker.execute {
            val result = runCatching { task() to Clones.list() }
            runOnUiThread {
                busy = false
                status.text = ""
                result.onSuccess { (error, list) ->
                    clones = list
                    filter()
                    error?.let { toast(it) }
                }.onFailure { toast(it.message ?: it.javaClass.simpleName) }
            }
        }
    }

    private fun filter() {
        shown = apps.filter { it.label.contains(query, ignoreCase = true) }
            .sortedByDescending { it.pkg in clones }
        adapter.notifyDataSetChanged()
    }

    private fun onPick(app: App) {
        if (busy) return
        val users = clones[app.pkg].orEmpty()
        if (users.isEmpty()) {
            confirm("¿Clonar ${app.label}?") { run("Clonando…") { Clones.create(app.pkg) } }
            return
        }
        val options = users.map { "Abrir clon ${it + 1}" } + "Crear otro clon"
        AlertDialog.Builder(this).setTitle(app.label)
            .setItems(options.toTypedArray()) { _, i ->
                if (i < users.size) run("Abriendo…") { Clones.launch(app.pkg, users[i]) }
                else run("Clonando…") { Clones.create(app.pkg) }
            }
            .setNeutralButton("Administrar") { _, _ -> manage(app, users) }
            .show()
    }

    private fun manage(app: App, users: List<Int>) {
        val options = users.map { "Actualizar clon ${it + 1}" } + users.map { "Borrar clon ${it + 1}" }
        AlertDialog.Builder(this).setTitle(app.label)
            .setItems(options.toTypedArray()) { _, i ->
                if (i < users.size) {
                    run("Actualizando…") { Clones.install(app.pkg, users[i]) }
                } else {
                    val user = users[i - users.size]
                    confirm("Se borran los datos del clon ${user + 1}.") {
                        run("Borrando…") { Clones.remove(app.pkg, user) }
                    }
                }
            }.show()
    }

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Sí") { _, _ -> action() }
            .setNegativeButton("No", null).show()
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private inner class AppsAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView as? LinearLayout ?: LinearLayout(this@MainActivity).apply {
                setPadding(0, dp(8), 0, dp(8))
                gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(context), LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(TextView(context).apply { textSize = 16f; setPadding(dp(12), 0, 0, 0) })
            }
            val app = shown[position]
            val count = clones[app.pkg]?.size ?: 0
            (row.getChildAt(0) as ImageView).setImageDrawable(app.info.loadIcon(packageManager))
            (row.getChildAt(1) as TextView).text =
                if (count > 0) "${app.label}\n✓ Clones: $count" else app.label
            return row
        }
    }
}
