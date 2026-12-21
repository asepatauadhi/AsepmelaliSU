package me.weishu.kernelsu.ui.integrity

import android.content.Context
import android.os.Build
import android.system.Os
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.execRootCommand
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class AuditSeverity { PASS, WARN, FAIL }

@Immutable
data class IntegrityCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val severity: AuditSeverity
)

@Immutable
data class IntegrityAuditReport(
    val score: Int = 0,
    val isRedmi8Olive: Boolean = false,
    val deviceSummary: String = "",
    val checks: List<IntegrityCheckItem> = emptyList(),
    val hasOliveGuardModule: Boolean = false,
    val hasZygisk: Boolean = false,
    val hasPifModule: Boolean = false,
    val hasTrickyStore: Boolean = false,
    val hasRootHider: Boolean = false,
    val activePifModel: String = "Belum terpasang",
    val leakedFolders: List<String> = emptyList(),
    val rootReady: Boolean = false
)

@Immutable
data class RecommendedIntegrityModule(
    val id: String,
    val name: String,
    val subtitle: String,
    val githubRepo: String,
    val assetKeyword: String,
    val fallbackUrl: String,
    val installed: Boolean
)

object IntegrityEngine {

    private val PIF_SOURCES = listOf(
        "https://raw.githubusercontent.com/chiteroman/PlayIntegrityFix/main/module/pif.json",
        "https://raw.githubusercontent.com/osm0sis/PlayIntegrityFork/main/module/custom.pif.json"
    )

    // Certified fallback PIF payload if offline or upstream raw unreachable
    private const val FALLBACK_PIF_JSON = """{
  "MANUFACTURER": "Google",
  "MODEL": "Pixel 8 Pro",
  "FINGERPRINT": "google/husky_beta/husky:15/AP41.240925.009/12534705:user/release-keys",
  "BRAND": "google",
  "PRODUCT": "husky_beta",
  "DEVICE": "husky",
  "RELEASE": "15",
  "ID": "AP41.240925.009",
  "INCREMENTAL": "12534705",
  "TYPE": "user",
  "TAGS": "release-keys",
  "SECURITY_PATCH": "2024-10-05",
  "DEVICE_INITIAL_SDK_INT": "25"
}"""

    private val INDONESIAN_SENSITIVE_APPS = listOf(
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "id.dana",
        "com.gojek.app",
        "com.ovo.id",
        "com.bca",
        "com.bca.mybca.omni.android",
        "id.co.bri.brimo",
        "com.bmri.livin",
        "src.com.bni",
        "com.bni.wondr",
        "com.shopee.id",
        "com.tokopedia.tkpd",
        "com.grabtaxi.passenger",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.mobile.legends",
        "com.tencent.ig",
        "com.miHoYo.GenshinImpact",
        "com.whatsapp",
        "com.whatsapp.w4b"
    )

    suspend fun runFullAudit(): IntegrityAuditReport = withContext(Dispatchers.IO) {
        val kState = AsepKernelState.refresh()
        val rootOk = kState.hasRootBridge || kState.isNativeManager
        val uname = runCatching { Os.uname().release }.getOrDefault("")
        val device = Build.DEVICE ?: "unknown"
        val model = Build.MODEL ?: "Android"
        val isOlive = kState.isRedmi8Olive

        if (!rootOk) {
            return@withContext IntegrityAuditReport(
                score = 0,
                isRedmi8Olive = isOlive,
                deviceSummary = "$model ($device) · Kernel $uname",
                rootReady = false,
                checks = listOf(
                    IntegrityCheckItem(
                        id = "root",
                        title = "Akses Root Bridge Diperlukan",
                        detail = "Izinkan akses Root untuk AsepmelaliSU di aplikasi KernelSU asli agar audit & perbaikan Play Integrity dapat dijalankan.",
                        severity = AuditSeverity.FAIL
                    )
                )
            )
        }

        fun prop(name: String): String =
            execRootCommand("getprop $name").out.joinToString("").trim()

        val vbState = prop("ro.boot.verifiedbootstate")
        val vbDevice = prop("ro.boot.vbmeta.device_state")
        val flashLocked = prop("ro.boot.flash.locked")
        val buildTags = prop("ro.build.tags")
        val buildType = prop("ro.build.type")
        val debuggable = prop("ro.debuggable")
        val oemUnlock = prop("sys.oem_unlock_allowed")
        val seLinux = kState.seLinuxRaw

        val modulesOut = execRootCommand("ls -1 /data/adb/modules 2>/dev/null").out.map { it.trim().lowercase() }
        val disabledOut = execRootCommand("for d in /data/adb/modules/*; do [ -f \"\$d/disable\" ] && basename \"\$d\"; done 2>/dev/null")
            .out.map { it.trim().lowercase() }.toSet()
        val activeMods = modulesOut.filter { it.isNotBlank() && it !in disabledOut }

        val hasOliveGuard = activeMods.any { it.contains("asepmelali_olive_pif_guard") }
        val hasZygisk = activeMods.any {
            it.contains("zygisk") && !it.contains("assistant") && !it.contains("detach") && !it.contains("lsposed")
        }
        val hasPif = activeMods.any { it.contains("playintegrity") || it.contains("pif") }
        val hasTricky = activeMods.any { it.contains("tricky") }
        val hasHider = activeMods.any {
            it.contains("shamiko") || it.contains("assistant") || it.contains("nohello") || it.contains("susfs") || it.contains("treatwheel")
        }

        // Check active pif.json
        val pifContent = execRootCommand(
            "cat /data/adb/modules/playintegrityfix/custom.pif.json 2>/dev/null || cat /data/adb/modules/playintegrityfix/pif.json 2>/dev/null || cat /data/adb/pif.json 2>/dev/null"
        ).out.joinToString("\n").trim()

        val pifModel = runCatching {
            if (pifContent.startsWith("{")) {
                val obj = JSONObject(pifContent)
                val m = obj.optString("MODEL", "")
                val d = obj.optString("DEVICE", "")
                val sp = obj.optString("SECURITY_PATCH", "")
                if (m.isNotBlank()) "$m ($d) · Patch $sp" else "Format custom.pif.json aktif"
            } else "Belum ada pif.json"
        }.getOrDefault("Belum ada pif.json")

        val hasKeybox = execRootCommand("[ -s /data/adb/tricky_store/keybox.xml ] && echo OK").out.any { it.trim() == "OK" }
        val targetCount = execRootCommand("wc -l < /data/adb/tricky_store/target.txt 2>/dev/null || echo 0")
            .out.firstOrNull()?.trim()?.toIntOrNull() ?: 0

        val leaked = execRootCommand(
            "for p in /sdcard/TWRP /sdcard/Fox /sdcard/OrangeFox /sdcard/Magisk /sdcard/KernelSU /data/adb/magisk; do [ -e \"\$p\" ] && echo \"\$p\"; done"
        ).out.map { it.trim() }.filter { it.isNotBlank() }

        val checks = mutableListOf<IntegrityCheckItem>()
        var score = 0

        // 1. Bootloader spoof props
        val bootClean = (vbState == "green") && (vbDevice == "locked" || vbDevice.isEmpty()) && (flashLocked == "1" || flashLocked.isEmpty())
        if (bootClean) {
            score += 18
            checks += IntegrityCheckItem("boot_props", "Status Bootloader Tersamar", "verifiedbootstate=$vbState · flash.locked=${flashLocked.ifEmpty { "1" }}", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("boot_props", "Bootloader Terdeteksi Unlocked!", "verifiedbootstate=${vbState.ifEmpty { "orange" }}, vbmeta=${vbDevice.ifEmpty { "unlocked" }}, flash.locked=${flashLocked.ifEmpty { "0" }}. Pasang Asepmelali Guard untuk menutup bocor ini!", AuditSeverity.FAIL)
        }

        // 2. Build security props
        val buildClean = (buildTags == "release-keys") && (buildType == "user") && (debuggable == "0") && (oemUnlock != "1")
        if (buildClean) {
            score += 14
            checks += IntegrityCheckItem("build_props", "Properti Build Aman", "type=$buildType · tags=$buildTags · debuggable=$debuggable", AuditSeverity.PASS)
        } else {
            score += 4
            checks += IntegrityCheckItem("build_props", "Properti Build Bocor (Debug/Test-Keys)", "type=$buildType, tags=$buildTags, debuggable=$debuggable, oem_unlock=$oemUnlock", AuditSeverity.WARN)
        }

        // 3. SELinux
        if (seLinux.equals("Enforcing", true)) {
            score += 12
            checks += IntegrityCheckItem("selinux", "SELinux Enforcing", "Kebijakan SELinux aktif normal (Enforcing).", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("selinux", "SELinux $seLinux (Beresiko)", "Play Integrity & m-Banking sering menolak SELinux Permissive.", AuditSeverity.FAIL)
        }

        // 4. Zygisk
        if (hasZygisk) {
            score += 14
            checks += IntegrityCheckItem("zygisk", "Zygisk Engine Aktif", "ReZygisk / Zygisk Next terdeteksi aktif.", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("zygisk", "Zygisk Belum Terpasang", "Wajib untuk menjalankan PlayIntegrityFork & menyembunyikan root di Redmi 8.", AuditSeverity.FAIL)
        }

        // 5. PlayIntegrityFork / PIF
        if (hasPif) {
            score += 14
            checks += IntegrityCheckItem("pif", "PlayIntegrityFork / PIF Aktif", "Fingerprint: $pifModel", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("pif", "PlayIntegrityFork Belum Terpasang", "Pasang PlayIntegrityFork di tombol bawah agar DEVICE Integrity lulus.", AuditSeverity.FAIL)
        }

        // 6. Asepmelali Olive Anti-Leak Guard
        if (hasOliveGuard) {
            score += 10
            checks += IntegrityCheckItem("olive_guard", "Asepmelali Anti-Leak Guard Aktif", "Proteksi resetprop bootloader, Xiaomi warranty_bit & kebersihan runtime aktif.", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("olive_guard", "Modul Asepmelali Guard Belum Terpasang", "Rekomendasi khusus Redmi 8 (olive) untuk menutup kebocoran bootloader & MIUI props.", AuditSeverity.WARN)
        }

        // 7. Root Hider / TrickyStore
        if (hasTricky || hasHider) {
            score += 10
            val detail = buildString {
                if (hasTricky) append("TrickyStore (${if (hasKeybox) "keybox OK" else "tanpa keybox"}, $targetCount target) ")
                if (hasHider) append("· Root Hider aktif")
            }.trim()
            checks += IntegrityCheckItem("tricky", "Proteksi Attestation & Hide Root", detail, AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("tricky", "TrickyStore / Zygisk Assistant Opsional", "Tambahkan untuk menyembunyikan root dari e-Wallet, Mobile Banking, & Game.", AuditSeverity.WARN)
        }

        // 8. Storage traces
        if (leaked.isEmpty()) {
            score += 8
            checks += IntegrityCheckItem("traces", "Penyimpanan Bersih dari Jejak Root", "Tidak ditemukan folder TWRP/OrangeFox/Magisk yang bocor.", AuditSeverity.PASS)
        } else {
            checks += IntegrityCheckItem("traces", "Ditemukan ${leaked.size} Folder Jejak Root/Recovery", leaked.joinToString(", "), AuditSeverity.WARN)
        }

        // 9. Kernel string info (Redmi 8 LOLZ 4.9 awareness)
        val kernelSuspicious = uname.contains("ksu", true) || uname.contains("dirty", true) || uname.contains("magisk", true)
        checks += IntegrityCheckItem(
            id = "kernel_uname",
            title = if (isOlive) "Kernel Redmi 8 (olive): $uname" else "Kernel: $uname",
            detail = if (kernelSuspicious)
                "Nama kernel mengandung kata sensitif — pastikan Zygisk Assistant / Umount aktif untuk aplikasi perbankan."
            else
                "String kernel aman (${if (isOlive) "profil Redmi 8 / SDM439 terdeteksi" else "standar"}).",
            severity = if (kernelSuspicious) AuditSeverity.WARN else AuditSeverity.PASS
        )

        IntegrityAuditReport(
            score = score.coerceIn(0, 100),
            isRedmi8Olive = isOlive,
            deviceSummary = "$model ($device) · Android ${Build.VERSION.RELEASE} · $uname",
            checks = checks,
            hasOliveGuardModule = hasOliveGuard,
            hasZygisk = hasZygisk,
            hasPifModule = hasPif,
            hasTrickyStore = hasTricky,
            hasRootHider = hasHider,
            activePifModel = pifModel,
            leakedFolders = leaked,
            rootReady = true
        )
    }

    fun getRecommendedStack(report: IntegrityAuditReport): List<RecommendedIntegrityModule> = listOf(
        RecommendedIntegrityModule(
            id = "rezygisk",
            name = "ReZygisk",
            subtitle = "Zygisk open-source ringan — stabil untuk KernelSU 4.9 Redmi 8",
            githubRepo = "PerformanC/ReZygisk",
            assetKeyword = "release",
            fallbackUrl = "https://github.com/PerformanC/ReZygisk/releases/latest",
            installed = report.hasZygisk
        ),
        RecommendedIntegrityModule(
            id = "playintegrityfork",
            name = "PlayIntegrityFork (osm0sis)",
            subtitle = "Fix BASIC & DEVICE Play Integrity + dukungan custom.pif.json",
            githubRepo = "osm0sis/PlayIntegrityFork",
            assetKeyword = ".zip",
            fallbackUrl = "https://github.com/osm0sis/PlayIntegrityFork/releases/latest",
            installed = report.hasPifModule
        ),
        RecommendedIntegrityModule(
            id = "trickystore",
            name = "TrickyStore",
            subtitle = "Spoof hardware keybox attestation & proteksi m-Banking",
            githubRepo = "5ec1cff/TrickyStore",
            assetKeyword = ".zip",
            fallbackUrl = "https://github.com/5ec1cff/TrickyStore/releases/latest",
            installed = report.hasTrickyStore
        ),
        RecommendedIntegrityModule(
            id = "zygisk_assistant",
            name = "Zygisk Assistant",
            subtitle = "Sembunyikan jejak root & mount KernelSU dari game & bank",
            githubRepo = "snake-4/Zygisk-Assistant",
            assetKeyword = ".zip",
            fallbackUrl = "https://github.com/snake-4/Zygisk-Assistant/releases/latest",
            installed = report.hasRootHider
        )
    )

    /**
     * Generates a genuine flashable KernelSU module ZIP tailored for Redmi 8 (olive) & Android 11+
     * that safely spoofs leaked bootloader/verified-boot/build/warranty properties using resetprop.
     */
    suspend fun buildOliveGuardModuleZip(context: Context): File = withContext(Dispatchers.IO) {
        val outFile = File(context.cacheDir, "AsepmelaliSU_Olive_PIF_Guard_v1.2.zip")
        if (outFile.exists()) outFile.delete()

        val moduleProp = """
            id=asepmelali_olive_pif_guard
            name=AsepmelaliSU Anti-Leak & Redmi 8 Olive Guard
            version=v1.2
            versionCode=120
            author=AsepmelaliSU
            description=Menutup kebocoran bootloader unlocked, verifiedbootstate, debuggable, test-keys, dan properti sensitif Xiaomi/Redmi 8 (olive) agar root tidak terdeteksi Play Integrity & m-Banking.
        """.trimIndent() + "\n"

        val customizeSh = """
            #!/system/bin/sh
            ui_print "=============================================="
            ui_print "  AsepmelaliSU Anti-Leak & Redmi 8 Guard v1.2 "
            ui_print "=============================================="
            DEV="$(getprop ro.product.device)"
            MOD="$(getprop ro.product.model)"
            VER="$(uname -r)"
            ui_print "- Perangkat : ${'$'}MOD (${'$'}DEV)"
            ui_print "- Kernel    : ${'$'}VER"
            ui_print "- Memasang proteksi resetprop Bootloader & Build..."
            ui_print "- Menyiapkan skrip post-fs-data & late_start service..."
            set_perm_recursive "${'$'}MODPATH" 0 0 0755 0644
            set_perm "${'$'}MODPATH/post-fs-data.sh" 0 0 0755
            set_perm "${'$'}MODPATH/service.sh" 0 0 0755
            set_perm "${'$'}MODPATH/action.sh" 0 0 0755
            ui_print "✔ AsepmelaliSU Anti-Leak Guard berhasil dipasang!"
            ui_print "- Silakan Reboot agar semua properti bootloader tersamar penuh."
        """.trimIndent() + "\n"

        val resetPropCore = """
            RESETPROP=""
            for bin in /data/adb/ksu/bin/resetprop /data/adb/magisk/resetprop /data/adb/ap/bin/resetprop /system/bin/resetprop; do
              if [ -x "${'$'}bin" ]; then
                RESETPROP="${'$'}bin"
                break
              fi
            done
            [ -z "${'$'}RESETPROP" ] && exit 0

            safe_set() {
              cur="$(getprop "${'$'}1")"
              if [ -n "${'$'}cur" ] && [ "${'$'}cur" != "${'$'}2" ]; then
                "${'$'}RESETPROP" -n "${'$'}1" "${'$'}2" 2>/dev/null || "${'$'}RESETPROP" "${'$'}1" "${'$'}2" 2>/dev/null
              fi
            }

            # Verified Boot & Unlocked Bootloader Anti-Leak (Redmi 8 Olive + Generic)
            safe_set ro.boot.verifiedbootstate green
            safe_set vendor.boot.verifiedbootstate green
            safe_set ro.boot.vbmeta.device_state locked
            safe_set vendor.boot.vbmeta.device_state locked
            safe_set ro.boot.flash.locked 1
            safe_set ro.boot.veritymode enforcing
            safe_set ro.boot.warranty_bit 0
            safe_set ro.warranty_bit 0
            safe_set ro.vendor.boot.warranty_bit 0
            safe_set ro.vendor.warranty_bit 0
            safe_set ro.is_ever_orange 0
            safe_set ro.boot.realmebootstate green
            safe_set ro.boot.realme.lockstate 1
            safe_set sys.oem_unlock_allowed 0

            # Build & Debug Anti-Leak
            safe_set ro.debuggable 0
            safe_set ro.secure 1
            safe_set ro.adb.secure 1
            safe_set ro.build.type user
            safe_set ro.build.tags release-keys
            safe_set ro.system.build.type user
            safe_set ro.system.build.tags release-keys
            safe_set ro.vendor.build.type user
            safe_set ro.vendor.build.tags release-keys
            safe_set ro.odm.build.type user
            safe_set ro.odm.build.tags release-keys
            safe_set ro.product.build.type user
            safe_set ro.product.build.tags release-keys
            safe_set ro.bootimage.build.type user
            safe_set ro.bootimage.build.tags release-keys
            safe_set init.svc.adbd stopped
        """.trimIndent() + "\n"

        val postFsDataSh = "#!/system/bin/sh\n$resetPropCore"

        val serviceSh = """
            #!/system/bin/sh
            while [ "$(getprop sys.boot_completed)" != "1" ]; do
              sleep 2
            done
            $resetPropCore
            # Re-clean sensitive props after boot complete for Xiaomi/MIUI/AOSP 11
            "${'$'}RESETPROP" --delete persist.sys.usb.config.extra 2>/dev/null
            # Kill unstable GMS process once at boot so it reads sanitized properties
            pkill -f com.google.android.gms.unstable 2>/dev/null || true
        """.trimIndent() + "\n"

        val actionSh = """
            #!/system/bin/sh
            echo "========================================="
            echo "  AsepmelaliSU Anti-Leak Guard Refresh   "
            echo "========================================="
            $resetPropCore
            pkill -f com.google.android.gms.unstable 2>/dev/null || true
            echo "- verifiedbootstate : $(getprop ro.boot.verifiedbootstate)"
            echo "- vbmeta.device_state: $(getprop ro.boot.vbmeta.device_state)"
            echo "- flash.locked      : $(getprop ro.boot.flash.locked)"
            echo "- build.tags        : $(getprop ro.build.tags)"
            echo "- debuggable        : $(getprop ro.debuggable)"
            echo "✔ Properti anti-leak disegarkan & gms.unstable di-restart!"
        """.trimIndent() + "\n"

        val updateBinary = """
            #!/sbin/sh
            OUTFD=${'$'}2
            ZIPFILE=${'$'}3
            mount /data 2>/dev/null
            [ -f /data/adb/magisk/util_functions.sh ] && . /data/adb/magisk/util_functions.sh
            exit 0
        """.trimIndent() + "\n"

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addText(name: String, body: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addText("META-INF/com/google/android/update-binary", updateBinary)
            addText("META-INF/com/google/android/updater-script", "#MAGISK\n")
            addText("module.prop", moduleProp)
            addText("customize.sh", customizeSh)
            addText("post-fs-data.sh", postFsDataSh)
            addText("service.sh", serviceSh)
            addText("action.sh", actionSh)
        }
        outFile
    }

    /**
     * Fetches a fresh community PIF JSON from GitHub (with certified fallback) and installs it
     * for PlayIntegrityFork / PlayIntegrityFix + restarts gms.unstable.
     */
    suspend fun fetchAndApplyPifJson(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            var jsonBody: String? = null
            var sourceName = "Certified Built-in Fallback"

            for (url in PIF_SOURCES) {
                runCatching {
                    val req = Request.Builder().url(url).build()
                    ksuApp.okhttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string()?.trim()
                            if (!body.isNullOrEmpty() && body.startsWith("{")) {
                                JSONObject(body) // Validate valid JSON
                                jsonBody = body
                                sourceName = url.substringAfter("githubusercontent.com/").substringBefore("/main")
                            }
                        }
                    }
                }
                if (jsonBody != null) break
            }

            val finalJson = jsonBody ?: FALLBACK_PIF_JSON
            val parsed = JSONObject(finalJson)
            val modelLabel = "${parsed.optString("MODEL", "Pixel")} (${parsed.optString("DEVICE", "beta")})"

            val tmp = File(ksuApp.cacheDir, "custom.pif.json")
            tmp.writeText(finalJson)

            val script = """
                cp "${tmp.absolutePath}" /data/adb/pif.json
                chmod 0644 /data/adb/pif.json
                if [ -d /data/adb/modules/playintegrityfix ]; then
                  cp "${tmp.absolutePath}" /data/adb/modules/playintegrityfix/custom.pif.json
                  cp "${tmp.absolutePath}" /data/adb/modules/playintegrityfix/pif.json
                  chmod 0644 /data/adb/modules/playintegrityfix/custom.pif.json /data/adb/modules/playintegrityfix/pif.json
                fi
                pkill -f com.google.android.gms.unstable 2>/dev/null || true
            """.trimIndent()
            val res = execRootCommand(script, true)
            tmp.delete()
            if (!res.isSuccess) error("Gagal menulis pif.json: ${res.err.joinToString()}")
            "PIF diperbarui ke $modelLabel (sumber: $sourceName) & gms.unstable di-restart."
        }
    }

    /**
     * Generates /data/adb/tricky_store/target.txt automatically for GMS + detected banking/e-wallet/games.
     */
    suspend fun configureTrickyStoreTargets(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = ksuApp.packageManager
            val targets = linkedSetOf(
                "com.google.android.gms",
                "com.google.android.gsf",
                "com.android.vending"
            )
            for (pkg in INDONESIAN_SENSITIVE_APPS) {
                val installed = runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
                if (installed) targets.add(pkg)
            }
            val tmp = File(ksuApp.cacheDir, "tricky_target.txt")
            tmp.writeText(targets.joinToString("\n") + "\n")
            val res = execRootCommand(
                """
                mkdir -p /data/adb/tricky_store
                cp "${tmp.absolutePath}" /data/adb/tricky_store/target.txt
                chmod 0644 /data/adb/tricky_store/target.txt
                pkill -f com.google.android.gms.unstable 2>/dev/null || true
                """.trimIndent(),
                true
            )
            tmp.delete()
            if (!res.isSuccess) error("Gagal menulis target.txt: ${res.err.joinToString()}")
            "Berhasil menerapkan ${targets.size} paket ke /data/adb/tricky_store/target.txt!"
        }
    }

    suspend fun clearPlayServicesAttestationCache(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = execRootCommand(
                """
                am force-stop com.android.vending 2>/dev/null || true
                pkill -f com.google.android.gms.unstable 2>/dev/null || true
                rm -rf /data/data/com.android.vending/cache/* 2>/dev/null || true
                rm -rf /data/data/com.google.android.gms/cache/* 2>/dev/null || true
                rm -rf /data/data/com.google.android.gms/code_cache/* 2>/dev/null || true
                """.trimIndent(),
                true
            )
            if (!res.isSuccess) error("Gagal membersihkan cache Play Services")
            "Cache Play Store & GMS attestation dibersihkan! Tunggu 10 detik lalu cek ulang Integrity."
        }
    }

    suspend fun cleanLeakedStorageFolders(paths: List<String>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safePaths = paths.filter {
                it.startsWith("/sdcard/") && !it.contains("..") && it.length > 9
            }
            if (safePaths.isEmpty()) return@runCatching "Tidak ada folder aman yang perlu dibersihkan."
            val cmd = safePaths.joinToString(" && ") { "rm -rf \"$it\"" }
            val res = execRootCommand(cmd, true)
            if (!res.isSuccess) error("Gagal menghapus sebagian folder: ${res.err.joinToString()}")
            "Berhasil membersihkan ${safePaths.size} folder jejak recovery/root!"
        }
    }
}
