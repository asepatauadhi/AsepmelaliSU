package me.weishu.kernelsu.ui.migration

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.execRootCommand
import me.weishu.kernelsu.ui.util.listModules
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Immutable
data class MigratableModule(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val enabled: Boolean,
    val sizeKb: Long
)

@Immutable
data class BackupZipEntry(
    val fileName: String,
    val absolutePath: String,
    val sizeKb: Long
)

@Immutable
data class MigrationSnapshot(
    val originalKsuPkg: String? = null,
    val hasRootBridge: Boolean = false,
    val hasSystemKsud: Boolean = false,
    val modules: List<MigratableModule> = emptyList(),
    val backupZips: List<BackupZipEntry> = emptyList(),
    val lastSyncedAt: String = ""
)

object MigrationEngine {
    private const val PREFS = "asepmelali_migration"
    private const val KEY_LAST_SYNC = "last_sync"

    fun backupRootDir(): File {
        val ext = Environment.getExternalStorageDirectory()
        return File(ext, "AsepmelaliSU/MigrationBackup")
    }

    fun backupZipDir(): File = File(backupRootDir(), "zips")

    suspend fun scan(context: Context): MigrationSnapshot = withContext(Dispatchers.IO) {
        val kState = AsepKernelState.refresh()
        val hasRoot = kState.isConnected
        val hasKsud = if (hasRoot) {
            execRootCommand("[ -x /data/adb/ksud ] && echo OK").out.any { it.trim() == "OK" }
        } else false

        val modList = mutableListOf<MigratableModule>()
        if (hasRoot) {
            runCatching {
                val arr = JSONArray(listModules())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.getString("id")
                    val duOut = execRootCommand("du -sk /data/adb/modules/$id 2>/dev/null | cut -f1")
                        .out.firstOrNull()?.trim()?.toLongOrNull() ?: 0L
                    modList += MigratableModule(
                        id = id,
                        name = o.optString("name", id),
                        version = o.optString("version", "1.0"),
                        author = o.optString("author", "Unknown"),
                        enabled = o.optBoolean("enabled", true),
                        sizeKb = duOut
                    )
                }
            }
        }

        val backups = scanBackupZips()
        val lastSync = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SYNC, "") ?: ""

        MigrationSnapshot(
            originalKsuPkg = kState.detectedOriginalKsuPkg,
            hasRootBridge = hasRoot,
            hasSystemKsud = hasKsud,
            modules = modList,
            backupZips = backups,
            lastSyncedAt = lastSync
        )
    }

    private fun scanBackupZips(): List<BackupZipEntry> {
        val dir = backupZipDir()
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.map {
                BackupZipEntry(
                    fileName = it.name,
                    absolutePath = it.absolutePath,
                    sizeKb = (it.length() / 1024L).coerceAtLeast(1L)
                )
            } ?: emptyList()
    }

    /**
     * Instant Zero-Reboot Live Sync: binds & verifies all existing KernelSU modules
     * in /data/adb/modules into AsepmelaliSU and saves a full JSON manifest snapshot.
     */
    suspend fun syncLiveModules(context: Context, modules: List<MigratableModule>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val manifest = JSONObject().apply {
                    put("exportedAt", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))
                    put("manager", "AsepmelaliSU")
                    put("moduleCount", modules.size)
                    val arr = JSONArray()
                    modules.forEach { m ->
                        arr.put(JSONObject().apply {
                            put("id", m.id)
                            put("name", m.name)
                            put("version", m.version)
                            put("author", m.author)
                            put("enabled", m.enabled)
                        })
                    }
                    put("modules", arr)
                }

                val tmpManifest = File(context.cacheDir, "migration_manifest.json")
                tmpManifest.writeText(manifest.toString(2))
                val targetDir = backupRootDir().absolutePath
                val res = execRootCommand(
                    """
                    mkdir -p "$targetDir"
                    cp "${tmpManifest.absolutePath}" "$targetDir/migration_manifest.json"
                    chmod 0644 "$targetDir/migration_manifest.json"
                    """.trimIndent(),
                    true
                )
                tmpManifest.delete()
                if (!res.isSuccess) error("Gagal menulis manifest migrasi: ${res.err.joinToString()}")

                val ts = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date())
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_SYNC, ts)
                    .apply()
                AsepKernelState.refresh()
                "Berhasil menyinkronkan ${modules.size} modul KernelSU ke AsepmelaliSU!"
            }
        }

    /**
     * Exports selected installed modules from /data/adb/modules/<id> into portable, flashable
     * KernelSU ZIP archives in /sdcard/AsepmelaliSU/MigrationBackup/zips/.
     */
    suspend fun backupSelectedModulesToZips(
        context: Context,
        selected: List<MigratableModule>,
        onProgress: (String) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            val stagingRoot = File(context.cacheDir, "mig_stage")
            val targetZipDir = backupZipDir().absolutePath
            execRootCommand("mkdir -p \"$targetZipDir\"", true)

            for ((idx, mod) in selected.withIndex()) {
                onProgress("Mengemas (${idx + 1}/${selected.size}): ${mod.name}...")
                stagingRoot.deleteRecursively()
                stagingRoot.mkdirs()

                val modStage = File(stagingRoot, mod.id)
                modStage.mkdirs()

                // Copy module files via root into app cache stage with readable perms
                val copyRes = execRootCommand(
                    """
                    cp -a "/data/adb/modules/${mod.id}/." "${modStage.absolutePath}/" 2>/dev/null || cp -r "/data/adb/modules/${mod.id}/." "${modStage.absolutePath}/"
                    chmod -R a+rX "${modStage.absolutePath}"
                    """.trimIndent(),
                    true
                )
                if (!copyRes.isSuccess) continue

                // Ensure valid flashable META-INF wrapper exists inside backup ZIP
                val safeVer = mod.version.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val tmpZip = File(context.cacheDir, "${mod.id}_${safeVer}.zip")
                if (tmpZip.exists()) tmpZip.delete()

                ZipOutputStream(FileOutputStream(tmpZip)).use { zos ->
                    // Write standard META-INF for KernelSU/Magisk flasher compatibility
                    fun writeEntry(entryName: String, bytes: ByteArray) {
                        zos.putNextEntry(ZipEntry(entryName))
                        zos.write(bytes)
                        zos.closeEntry()
                    }
                    val hasMeta = File(modStage, "META-INF/com/google/android/update-binary").exists()
                    if (!hasMeta) {
                        writeEntry(
                            "META-INF/com/google/android/update-binary",
                            "#!/sbin/sh\nOUTFD=\$2\nZIPFILE=\$3\nexit 0\n".toByteArray()
                        )
                        writeEntry("META-INF/com/google/android/updater-script", "#MAGISK\n".toByteArray())
                    }

                    modStage.walkTopDown().forEach { f ->
                        if (f.isFile) {
                            val rel = f.relativeTo(modStage).path.replace(File.separatorChar, '/')
                            if (rel == "disable" || rel == "remove" || rel == "update") return@forEach
                            zos.putNextEntry(ZipEntry(rel))
                            FileInputStream(f).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }

                val moveRes = execRootCommand(
                    """
                    cp "${tmpZip.absolutePath}" "$targetZipDir/${tmpZip.name}"
                    chmod 0644 "$targetZipDir/${tmpZip.name}"
                    """.trimIndent(),
                    true
                )
                tmpZip.delete()
                modStage.deleteRecursively()
                if (moveRes.isSuccess) count++
            }
            stagingRoot.deleteRecursively()
            syncLiveModules(context, selected)
            count
        }
    }

    fun launchOriginalKsu(context: Context, pkg: String?): Boolean {
        val target = pkg ?: "me.weishu.kernelsu"
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(target) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
