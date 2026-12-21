package me.weishu.kernelsu.ui.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.system.Os
import android.util.Log
import androidx.compose.runtime.Immutable
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.IKsuInterface
import me.weishu.kernelsu.KernelVersion
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.getKernelVersion
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.KsuService
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Immutable
data class KernelSnapshot(
    val isLoading: Boolean = true,
    val isNativeManager: Boolean = false,
    val hasRootBridge: Boolean = false,
    val ksuVersion: Int? = null,
    val isSafeMode: Boolean = false,
    val isLkmMode: Boolean? = null,
    val allowListUids: Set<Int> = emptySet(),
    val moduleCount: Int = 0,
    val hasMagisk: Boolean = false,
    val isOverlayAvailable: Boolean = true,
    val seLinuxRaw: String = "Unknown",
    val kernelVersion: KernelVersion = KernelVersion(-1, -1, -1),
    val kernelRelease: String = "",
    val deviceModel: String = Build.MODEL ?: "Android",
    val deviceCodename: String = Build.DEVICE ?: "unknown",
    val isRedmi8Olive: Boolean = false,
    val detectedOriginalKsuPkg: String? = null,
    val activeKsudPath: String = "/data/adb/ksud"
) {
    val isConnected: Boolean
        get() = isNativeManager || hasRootBridge

    val superuserCount: Int
        get() = allowListUids.size
}

/**
 * Single source of truth for KernelSU + Root Bridge state.
 * Runs 100% asynchronously on Dispatchers.IO so Composables NEVER block the UI thread.
 */
object AsepKernelState {
    private const val TAG = "AsepKernelState"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(KernelSnapshot())
    val state: StateFlow<KernelSnapshot> = _state.asStateFlow()

    private val KNOWN_KSU_PACKAGES = listOf(
        "me.weishu.kernelsu",
        "com.rifsxd.ksunext",
        "com.sukisu.ultra",
        "me.bmax.apatch"
    )

    fun refreshAsync(forceReconnect: Boolean = false) {
        scope.launch {
            refresh(forceReconnect)
        }
    }

    suspend fun refresh(forceReconnect: Boolean = false): KernelSnapshot = withContext(Dispatchers.IO) {
        if (forceReconnect) {
            KsuCli.resetShells()
        }

        val kv = getKernelVersion()
        val unameRel = runCatching { Os.uname().release }.getOrDefault("")
        val device = (Build.DEVICE ?: "").lowercase()
        val product = (Build.PRODUCT ?: "").lowercase()
        val model = Build.MODEL ?: "Android"
        val isOlive = device.contains("olive") || product.contains("olive") ||
            model.contains("Redmi 8", ignoreCase = true) || unameRel.contains("lolz", ignoreCase = true)

        val origPkg = detectInstalledOriginalKsu(ksuApp)

        val nativeManager = runCatching { Natives.becomeManager(ksuApp.packageName) }.getOrDefault(false)
        if (nativeManager) {
            runCatching { install() }
        }

        val shell = getRootShell()
        val rootOk = shell.isRoot
        val ksudPath = getKsuDaemonPath(shell)

        var ksuVer: Int? = null
        var safeMode = false
        var lkm: Boolean? = null
        var allowSet: Set<Int> = emptySet()

        if (nativeManager) {
            val v = runCatching { Natives.version }.getOrDefault(-1)
            if (v > 0) {
                ksuVer = v
                safeMode = runCatching { Natives.isSafeMode }.getOrDefault(false)
                lkm = if (v >= Natives.MINIMAL_SUPPORTED_KERNEL_LKM && kv.isGKI()) {
                    runCatching { Natives.isLkmMode }.getOrNull()
                } else null
                allowSet = runCatching { Natives.allowList.toSet() }.getOrDefault(emptySet())
            }
        } else if (rootOk) {
            // Query kernel prctl inside RootService (uid=0) where kernel allows from_root!
            val bridgeData = queryViaRootService(kv)
            if (bridgeData != null) {
                ksuVer = bridgeData.version.takeIf { it > 0 }
                safeMode = bridgeData.safeMode
                lkm = bridgeData.lkmMode
                allowSet = bridgeData.allowList
            }
            if (ksuVer == null) {
                // Fallback parse version from ksud -V
                val ksudVerOut = ShellUtils.fastCmd(shell, "\"$ksudPath\" -V 2>/dev/null || /data/adb/ksud -V 2>/dev/null").trim()
                val match = Regex("(\\d{4,6})").find(ksudVerOut)
                ksuVer = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
        }

        val modCount = if (rootOk) getModuleCount() else 0
        val magisk = if (rootOk) hasMagisk() else false
        val overlayOk = if (rootOk) overlayFsAvailable() else true
        val selinux = querySELinuxRaw()

        val snapshot = KernelSnapshot(
            isLoading = false,
            isNativeManager = nativeManager,
            hasRootBridge = rootOk,
            ksuVersion = ksuVer,
            isSafeMode = safeMode,
            isLkmMode = lkm,
            allowListUids = allowSet,
            moduleCount = modCount,
            hasMagisk = magisk,
            isOverlayAvailable = overlayOk,
            seLinuxRaw = selinux,
            kernelVersion = kv,
            kernelRelease = unameRel,
            deviceModel = model,
            deviceCodename = Build.DEVICE ?: "unknown",
            isRedmi8Olive = isOlive,
            detectedOriginalKsuPkg = origPkg,
            activeKsudPath = ksudPath
        )
        _state.value = snapshot
        snapshot
    }

    private data class BridgeResult(
        val version: Int,
        val safeMode: Boolean,
        val lkmMode: Boolean?,
        val allowList: Set<Int>
    )

    private suspend fun queryViaRootService(kv: KernelVersion): BridgeResult? {
        return withTimeoutOrNull(4500L) {
            try {
                val (binder, _) = bindRootService()
                val iface = IKsuInterface.Stub.asInterface(binder)
                val v = iface.kernelVersion
                val safe = iface.isSafeMode
                val lkm = if (v >= Natives.MINIMAL_SUPPORTED_KERNEL_LKM && kv.isGKI()) iface.isLkmMode else null
                val list = iface.allowList?.toSet() ?: emptySet()
                withContext(Dispatchers.Main) {
                    runCatching { KsuService.stop(Intent(ksuApp, KsuService::class.java)) }
                }
                BridgeResult(v, safe, lkm, list)
            } catch (t: Throwable) {
                Log.w(TAG, "RootService query failed: ${t.message}")
                null
            }
        }
    }

    private suspend fun bindRootService(): Pair<IBinder, ServiceConnection> = suspendCoroutine { cont ->
        var resumed = false
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                if (!resumed && service != null) {
                    resumed = true
                    cont.resume(service to this)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {}
        }
        val intent = Intent(ksuApp, KsuService::class.java)
        val task = KsuService.bindOrTask(intent, Shell.EXECUTOR, conn)
        task?.let { KsuCli.SHELL.execTask(it) }
    }

    private fun detectInstalledOriginalKsu(context: Context): String? {
        val pm = context.packageManager
        for (pkg in KNOWN_KSU_PACKAGES) {
            if (pkg == context.packageName) continue
            val found = runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
            if (found) return pkg
        }
        return null
    }

    private fun querySELinuxRaw(): String {
        return runCatching {
            val shell = Shell.Builder.create()
                .setFlags(Shell.FLAG_REDIRECT_STDERR)
                .build("sh")
            val out = ArrayList<String>()
            val result = shell.use {
                it.newJob().add("getenforce").to(out, out).exec()
            }
            val text = result.out.joinToString("\n").trim()
            when {
                result.isSuccess && text in listOf("Enforcing", "Permissive", "Disabled") -> text
                text.endsWith("Permission denied") -> "Enforcing"
                else -> "Unknown"
            }
        }.getOrDefault("Unknown")
    }
}
