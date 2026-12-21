package me.weishu.kernelsu.ui.util

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Parcelable
import android.os.SystemClock
import android.provider.OpenableColumns
import android.system.Os
import android.util.Log
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ksuApp
import org.json.JSONArray
import java.io.File

private const val TAG = "AsepKsuCli"
private const val SYSTEM_KSUD_PATH = "/data/adb/ksud"

fun getBundledKsuDaemonPath(): String {
    return ksuApp.applicationInfo.nativeLibraryDir + File.separator + "libksud.so"
}

/**
 * Prefers the active /data/adb/ksud binary installed by the device's KernelSU kernel
 * (critical for non-GKI 4.9 kernels like Redmi 8 LOLZ v0.9.5) and falls back to bundled libksud.so.
 */
fun getKsuDaemonPath(shell: Shell? = null): String {
    val bundled = getBundledKsuDaemonPath()
    if (shell != null && shell.isRoot) {
        val exists = ShellUtils.fastCmdResult(shell, "[ -x $SYSTEM_KSUD_PATH ]")
        if (exists) return SYSTEM_KSUD_PATH
    }
    return bundled
}

data class FlashResult(val code: Int, val err: String, val showReboot: Boolean) {
    constructor(result: Shell.Result, showReboot: Boolean) : this(
        result.code,
        result.err.joinToString("\n"),
        showReboot
    )

    constructor(result: Shell.Result) : this(result, result.isSuccess)
}

object KsuCli {
    @Volatile
    private var cachedShell: Shell? = null

    @Volatile
    private var cachedGlobalShell: Shell? = null

    val SHELL: Shell
        get() {
            val current = cachedShell
            if (current != null && current.isAlive) return current
            return synchronized(this) {
                val again = cachedShell
                if (again != null && again.isAlive) again
                else createRootShell(false).also { cachedShell = it }
            }
        }

    val GLOBAL_MNT_SHELL: Shell
        get() {
            val current = cachedGlobalShell
            if (current != null && current.isAlive) return current
            return synchronized(this) {
                val again = cachedGlobalShell
                if (again != null && again.isAlive) again
                else createRootShell(true).also { cachedGlobalShell = it }
            }
        }

    fun resetShells() {
        synchronized(this) {
            runCatching { cachedShell?.close() }
            runCatching { cachedGlobalShell?.close() }
            cachedShell = null
            cachedGlobalShell = null
        }
    }
}

fun getRootShell(globalMnt: Boolean = false): Shell {
    return if (globalMnt) KsuCli.GLOBAL_MNT_SHELL else KsuCli.SHELL
}

inline fun <T> withNewRootShell(
    globalMnt: Boolean = false,
    block: Shell.() -> T
): T {
    return createRootShell(globalMnt).use(block)
}

fun Uri.getFileName(context: Context): String? {
    var fileName: String? = null
    val contentResolver: ContentResolver = context.contentResolver
    val cursor: Cursor? = contentResolver.query(this, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            fileName = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
    }
    return fileName
}

fun createRootShell(globalMnt: Boolean = false): Shell {
    Shell.enableVerboseLogging = BuildConfig.DEBUG
    val builder = Shell.Builder.create()
    val bundled = getBundledKsuDaemonPath()
    return try {
        val ksuShell = if (globalMnt) {
            builder.build(bundled, "debug", "su", "-g")
        } else {
            builder.build(bundled, "debug", "su")
        }
        if (ksuShell.isRoot) {
            ksuShell
        } else {
            runCatching { ksuShell.close() }
            trySuFallback(builder, globalMnt)
        }
    } catch (e: Throwable) {
        Log.w(TAG, "libksud debug su failed, trying su fallback: ${e.message}")
        trySuFallback(builder, globalMnt)
    }
}

private fun trySuFallback(builder: Shell.Builder, globalMnt: Boolean): Shell {
    return try {
        val s = if (globalMnt) {
            builder.build("su", "-mm")
        } else {
            builder.build("su")
        }
        if (s.isRoot) s else {
            runCatching { s.close() }
            try {
                builder.build("su")
            } catch (_: Throwable) {
                builder.build("sh")
            }
        }
    } catch (e: Throwable) {
        Log.w(TAG, "su failed, falling back to non-root sh: ${e.message}")
        builder.build("sh")
    }
}

fun execKsud(args: String, newShell: Boolean = false): Boolean {
    return if (newShell) {
        withNewRootShell {
            val ksud = getKsuDaemonPath(this)
            ShellUtils.fastCmdResult(this, "\"$ksud\" $args")
        }
    } else {
        val shell = getRootShell()
        val ksud = getKsuDaemonPath(shell)
        ShellUtils.fastCmdResult(shell, "\"$ksud\" $args")
    }
}

fun execRootCommand(cmd: String, globalMnt: Boolean = false): Shell.Result {
    val shell = getRootShell(globalMnt)
    return shell.newJob().add(cmd).to(ArrayList(), ArrayList()).exec()
}

fun execRootScriptWithIO(
    script: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
    showRebootOnSuccess: Boolean = false
): FlashResult {
    val res = flashWithIO(script, onStdout, onStderr)
    return FlashResult(res, showRebootOnSuccess && res.isSuccess)
}

fun install() {
    val start = SystemClock.elapsedRealtime()
    val magiskboot = File(ksuApp.applicationInfo.nativeLibraryDir, "libmagiskboot.so").absolutePath
    val result = execKsud("install --magiskboot $magiskboot", true)
    Log.w(TAG, "install result: $result, cost: ${SystemClock.elapsedRealtime() - start}ms")
}

fun listModules(): String {
    val shell = getRootShell()
    if (!shell.isRoot) return "[]"
    val ksud = getKsuDaemonPath(shell)
    val out = shell.newJob().add("\"$ksud\" module list").to(ArrayList(), null).exec().out
    val raw = out.joinToString("\n").trim()
    if (raw.startsWith("[")) return raw
    // Fallback: parse /data/adb/modules directly if ksud binary is older or returned non-JSON
    return listModulesFallbackFromFs(shell)
}

private fun listModulesFallbackFromFs(shell: Shell): String {
    val script = """
        for d in /data/adb/modules/*; do
          [ -d "${'$'}d" ] || continue
          id="${'$'}(basename "${'$'}d")"
          [ -f "${'$'}d/module.prop" ] || continue
          enabled="true"; [ -f "${'$'}d/disable" ] && enabled="false"
          remove="false"; [ -f "${'$'}d/remove" ] && remove="true"
          update="false"; [ -f "${'$'}d/update" ] && update="true"
          web="false"; [ -d "${'$'}d/webroot" ] && web="true"
          action="false"; [ -f "${'$'}d/action.sh" ] && action="true"
          echo "===MOD_START==="
          echo "id=${'$'}id"
          echo "enabled=${'$'}enabled"
          echo "remove=${'$'}remove"
          echo "update=${'$'}update"
          echo "web=${'$'}web"
          echo "action=${'$'}action"
          cat "${'$'}d/module.prop"
          echo "===MOD_END==="
        done
    """.trimIndent()
    val lines = shell.newJob().add(script).to(ArrayList(), null).exec().out
    val arr = JSONArray()
    var map: MutableMap<String, String>? = null
    for (line in lines) {
        when (line.trim()) {
            "===MOD_START===" -> map = mutableMapOf()
            "===MOD_END===" -> {
                map?.let { m ->
                    val id = m["id"] ?: return@let
                    val obj = org.json.JSONObject().apply {
                        put("id", id)
                        put("name", m["name"] ?: id)
                        put("author", m["author"] ?: "Unknown")
                        put("version", m["version"] ?: "1.0")
                        put("versionCode", m["versionCode"]?.toIntOrNull() ?: 0)
                        put("description", m["description"] ?: "")
                        put("enabled", m["enabled"] == "true")
                        put("update", m["update"] == "true")
                        put("remove", m["remove"] == "true")
                        put("updateJson", m["updateJson"] ?: "")
                        put("web", m["web"] == "true")
                        put("action", m["action"] == "true")
                    }
                    arr.put(obj)
                }
                map = null
            }
            else -> {
                val idx = line.indexOf('=')
                if (idx > 0 && map != null) {
                    val k = line.substring(0, idx).trim()
                    val v = line.substring(idx + 1).trim()
                    map!![k] = v
                }
            }
        }
    }
    return arr.toString()
}

fun getModuleCount(): Int {
    val result = listModules()
    return runCatching {
        JSONArray(result).length()
    }.getOrElse { 0 }
}

fun getSuperuserCount(): Int {
    val state = AsepKernelState.state.value
    if (state.allowListUids.isNotEmpty()) return state.allowListUids.size
    return runCatching { Natives.allowList.size }.getOrDefault(0)
}

fun toggleModule(id: String, enable: Boolean): Boolean {
    val cmd = if (enable) "module enable $id" else "module disable $id"
    val result = execKsud(cmd, true)
    if (result) return true
    // Direct filesystem fallback for older ksud compatibility
    val fsCmd = if (enable) {
        "rm -f /data/adb/modules/$id/disable"
    } else {
        "touch /data/adb/modules/$id/disable"
    }
    return execRootCommand(fsCmd, true).isSuccess
}

fun uninstallModule(id: String): Boolean {
    val result = execKsud("module uninstall $id", true)
    if (result) return true
    return execRootCommand("touch /data/adb/modules/$id/remove", true).isSuccess
}

private fun flashWithIO(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {
    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    return withNewRootShell(globalMnt = true) {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

fun flashModule(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val resolver = ksuApp.contentResolver
    val file = File(ksuApp.cacheDir, "module_${System.currentTimeMillis()}.zip")
    try {
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return FlashResult(-1, "Tidak dapat membaca berkas ZIP modul", false)
        return flashModuleFile(file, onStdout, onStderr)
    } finally {
        runCatching { file.delete() }
    }
}

fun flashModuleFile(
    file: File,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    if (!file.exists() || file.length() == 0L) {
        return FlashResult(-1, "Berkas ZIP tidak ditemukan atau kosong: ${file.name}", false)
    }
    val res = withNewRootShell(globalMnt = true) {
        val ksud = getKsuDaemonPath(this)
        val stdoutCallback = object : CallbackList<String?>() {
            override fun onAddElement(s: String?) {
                onStdout(s ?: "")
            }
        }
        val stderrCallback = object : CallbackList<String?>() {
            override fun onAddElement(s: String?) {
                onStderr(s ?: "")
            }
        }
        onStdout(">>> Engine: $ksud")
        onStdout(">>> File  : ${file.name} (${file.length() / 1024} KB)")
        newJob()
            .add("\"$ksud\" module install \"${file.absolutePath}\"")
            .to(stdoutCallback, stderrCallback)
            .exec()
    }
    Log.i(TAG, "flashModuleFile ${file.name} code=${res.code}")
    return FlashResult(res)
}

fun runModuleAction(
    moduleId: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Boolean {
    val shell = createRootShell(true)
    return shell.use { s ->
        val ksud = getKsuDaemonPath(s)
        val stdoutCallback = object : CallbackList<String?>() {
            override fun onAddElement(sLine: String?) {
                onStdout(sLine ?: "")
            }
        }
        val stderrCallback = object : CallbackList<String?>() {
            override fun onAddElement(sLine: String?) {
                onStderr(sLine ?: "")
            }
        }
        val result = s.newJob()
            .add("\"$ksud\" module action $moduleId || sh /data/adb/modules/$moduleId/action.sh")
            .to(stdoutCallback, stderrCallback)
            .exec()
        Log.i(TAG, "Module runAction $moduleId result=${result.code}")
        result.isSuccess
    }
}

fun restoreBoot(
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val magiskboot = File(ksuApp.applicationInfo.nativeLibraryDir, "libmagiskboot.so")
    val ksud = getKsuDaemonPath(getRootShell())
    val result = flashWithIO("\"$ksud\" boot-restore -f --magiskboot \"${magiskboot.absolutePath}\"", onStdout, onStderr)
    return FlashResult(result)
}

fun uninstallPermanently(
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val magiskboot = File(ksuApp.applicationInfo.nativeLibraryDir, "libmagiskboot.so")
    val ksud = getKsuDaemonPath(getRootShell())
    val result = flashWithIO("\"$ksud\" uninstall --magiskboot \"${magiskboot.absolutePath}\"", onStdout, onStderr)
    return FlashResult(result)
}

suspend fun shrinkModules(): Boolean = withContext(Dispatchers.IO) {
    execKsud("module shrink", true)
}

@Parcelize
sealed class LkmSelection : Parcelable {
    data class LkmUri(val uri: Uri) : LkmSelection()
    data class KmiString(val value: String) : LkmSelection()
    data object KmiNone : LkmSelection()
}

fun installBoot(
    bootUri: Uri?,
    lkm: LkmSelection,
    ota: Boolean,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val resolver = ksuApp.contentResolver

    val bootFile = bootUri?.let { uri ->
        with(resolver.openInputStream(uri)) {
            val bootFile = File(ksuApp.cacheDir, "boot.img")
            bootFile.outputStream().use { output ->
                this?.copyTo(output)
            }
            bootFile
        }
    }

    val magiskboot = File(ksuApp.applicationInfo.nativeLibraryDir, "libmagiskboot.so")
    var cmd = "boot-patch --magiskboot ${magiskboot.absolutePath}"

    cmd += if (bootFile == null) {
        " -f"
    } else {
        " -b ${bootFile.absolutePath}"
    }

    if (ota) {
        cmd += " -u"
    }

    var lkmFile: File? = null
    when (lkm) {
        is LkmSelection.LkmUri -> {
            lkmFile = with(resolver.openInputStream(lkm.uri)) {
                val file = File(ksuApp.cacheDir, "kernelsu-tmp-lkm.ko")
                file.outputStream().use { output ->
                    this?.copyTo(output)
                }
                file
            }
            cmd += " -m ${lkmFile.absolutePath}"
        }

        is LkmSelection.KmiString -> {
            cmd += " --kmi ${lkm.value}"
        }

        LkmSelection.KmiNone -> Unit
    }

    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    cmd += " -o $downloadsDir"

    val ksud = getKsuDaemonPath(getRootShell())
    val result = flashWithIO("\"$ksud\" $cmd", onStdout, onStderr)

    bootFile?.delete()
    lkmFile?.delete()

    return FlashResult(result, bootUri == null && result.isSuccess)
}

fun reboot(reason: String = "") {
    val shell = getRootShell()
    if (reason == "recovery") {
        ShellUtils.fastCmd(shell, "/system/bin/input keyevent 26")
    }
    ShellUtils.fastCmd(shell, "/system/bin/svc power reboot $reason || /system/bin/reboot $reason")
}

fun rootAvailable(): Boolean {
    return runCatching { getRootShell().isRoot }.getOrDefault(false)
}

fun isAbDevice(): Boolean {
    val shell = getRootShell()
    return ShellUtils.fastCmd(shell, "getprop ro.build.ab_update").trim().toBoolean()
}

fun isInitBoot(): Boolean {
    return !Os.uname().release.contains("android12-")
}

suspend fun getCurrentKmi(): String = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    ShellUtils.fastCmd(shell, "\"$ksud\" boot-info current-kmi")
}

suspend fun getSupportedKmis(): List<String> = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    val out = shell.newJob().add("\"$ksud\" boot-info supported-kmi").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun overlayFsAvailable(): Boolean {
    val shell = getRootShell()
    if (!shell.isRoot) return true
    return ShellUtils.fastCmdResult(shell, "cat /proc/filesystems | grep -q overlay || [ -d /data/adb/modules ]")
}

fun hasMagisk(): Boolean {
    val shell = getRootShell(true)
    if (!shell.isRoot) return false
    val result = shell.newJob().add("which magisk").exec()
    return result.isSuccess
}

fun isSepolicyValid(rules: String?): Boolean {
    if (rules == null) return true
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    val result = shell.newJob().add("\"$ksud\" sepolicy check '$rules'").to(ArrayList(), null).exec()
    return result.isSuccess
}

fun getSepolicy(pkg: String): String {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    val result = shell.newJob().add("\"$ksud\" profile get-sepolicy $pkg").to(ArrayList(), null).exec()
    return result.out.joinToString("\n")
}

fun setSepolicy(pkg: String, rules: String): Boolean {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    val result = shell.newJob().add("\"$ksud\" profile set-sepolicy $pkg '$rules'").to(ArrayList(), null).exec()
    return result.isSuccess
}

fun listAppProfileTemplates(): List<String> {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    return shell.newJob().add("\"$ksud\" profile list-templates").to(ArrayList(), null).exec().out
}

fun getAppProfileTemplate(id: String): String {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    return shell.newJob().add("\"$ksud\" profile get-template '$id'").to(ArrayList(), null).exec().out.joinToString("\n")
}

fun setAppProfileTemplate(id: String, template: String): Boolean {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    val escapedTemplate = template.replace("\"", "\\\"")
    val cmd = """"$ksud" profile set-template "$id" "$escapedTemplate'""""
    return shell.newJob().add(cmd).to(ArrayList(), null).exec().isSuccess
}

fun deleteAppProfileTemplate(id: String): Boolean {
    val shell = getRootShell()
    val ksud = getKsuDaemonPath(shell)
    return shell.newJob().add("\"$ksud\" profile delete-template '$id'").to(ArrayList(), null).exec().isSuccess
}

fun forceStopApp(packageName: String) {
    val shell = getRootShell()
    shell.newJob().add("am force-stop $packageName").exec()
}

fun launchApp(packageName: String) {
    val shell = getRootShell()
    shell.newJob()
        .add("cmd package resolve-activity --brief $packageName | tail -n 1 | xargs cmd activity start-activity -n")
        .exec()
}

fun restartApp(packageName: String) {
    forceStopApp(packageName)
    launchApp(packageName)
}
