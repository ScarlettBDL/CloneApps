package com.scarlett.cloneapps

import top.niunaijun.blackbox.BlackBoxCore

/** Cada clon es un "usuario virtual" distinto del motor. */
object Clones {
    private val core get() = BlackBoxCore.get()

    /** paquete -> números de usuario donde está clonado */
    fun list(): Map<String, List<Int>> = core.users
        .flatMap { user -> core.getInstalledPackages(0, user.id).map { it.packageName to user.id } }
        .groupBy({ it.first }, { it.second })
        .mapValues { it.value.sorted() }

    /** Instala o actualiza. Devuelve null si salió bien, o el error. */
    fun install(pkg: String, user: Int): String? {
        val result = core.installPackageAsUser(pkg, user)
        return if (result.success) null else result.msg ?: "Falló la instalación"
    }

    fun create(pkg: String): String? {
        val used = list()[pkg].orEmpty()
        return install(pkg, generateSequence(0) { it + 1 }.first { it !in used })
    }

    fun launch(pkg: String, user: Int): String? =
        if (core.launchApk(pkg, user)) null else "No se pudo abrir el clon"

    fun remove(pkg: String, user: Int): String? {
        core.uninstallPackageAsUser(pkg, user)
        return null
    }
}
