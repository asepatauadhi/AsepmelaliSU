package me.weishu.kernelsu.ui.viewmodel

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.IBinder
import android.os.Parcelable
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.parcelize.Parcelize
import me.weishu.kernelsu.IKsuInterface
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.KsuService
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.HanziToPinyin
import me.weishu.kernelsu.ui.util.KsuCli
import java.text.Collator
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class SuperUserViewModel : ViewModel() {

    companion object {
        private const val TAG = "SuperUserViewModel"
        private var apps by mutableStateOf<List<AppInfo>>(emptyList())
    }

    @Immutable
    @Parcelize
    data class AppInfo(
        val label: String,
        val packageInfo: PackageInfo,
        val profile: Natives.Profile?,
        val shouldUmount: Boolean = false
    ) : Parcelable {
        val packageName: String
            get() = packageInfo.packageName
        val uid: Int
            get() = packageInfo.applicationInfo!!.uid

        val allowSu: Boolean
            get() = profile != null && profile.allowSu
        val hasCustomProfile: Boolean
            get() {
                if (profile == null) return false
                return if (profile.allowSu) !profile.rootUseDefault else !profile.nonRootUseDefault
            }
    }

    var search by mutableStateOf("")
    var showSystemApps by mutableStateOf(false)
    var isRefreshing by mutableStateOf(false)
        private set

    private val sortedList by derivedStateOf {
        val comparator = compareBy<AppInfo> {
            when {
                it.allowSu -> 0
                it.hasCustomProfile -> 1
                else -> 2
            }
        }.then(compareBy(Collator.getInstance(Locale.getDefault()), AppInfo::label))
        apps.sortedWith(comparator).also {
            isRefreshing = false
        }
    }

    val appList by derivedStateOf {
        sortedList.filter {
            it.label.contains(search, true) ||
                it.packageName.contains(search, true) ||
                HanziToPinyin.getInstance().toPinyinString(it.label).contains(search, true)
        }.filter {
            it.uid == 2000 ||
                showSystemApps ||
                (it.packageInfo.applicationInfo!!.flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }
    }

    private suspend inline fun connectKsuService(
        crossinline onDisconnect: () -> Unit = {}
    ): Pair<IBinder, ServiceConnection> = suspendCoroutine {
        var resumed = false
        val connection = object : ServiceConnection {
            override fun onServiceDisconnected(name: ComponentName?) {
                onDisconnect()
            }

            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (!resumed && binder != null) {
                    resumed = true
                    it.resume(binder to this)
                }
            }
        }

        val intent = Intent(ksuApp, KsuService::class.java)
        val task = KsuService.bindOrTask(intent, Shell.EXECUTOR, connection)
        val shell = KsuCli.SHELL
        task?.let { t -> shell.execTask(t) }
    }

    private fun stopKsuService() {
        val intent = Intent(ksuApp, KsuService::class.java)
        runCatching { KsuService.stop(intent) }
    }

    suspend fun fetchAppList() {
        isRefreshing = true
        val kState = AsepKernelState.refresh()
        if (!kState.isConnected) {
            apps = emptyList()
            isRefreshing = false
            return
        }

        withContext(Dispatchers.IO) {
            val pm = ksuApp.packageManager
            val start = SystemClock.elapsedRealtime()
            val nativeMgr = kState.isNativeManager

            val serviceResult = withTimeoutOrNull(6000L) {
                connectKsuService { Log.w(TAG, "KsuService disconnected") }
            }

            val packages: List<PackageInfo>
            val allowSet: Set<Int>
            val umountMap = HashMap<Int, Boolean>()

            if (serviceResult != null) {
                val iface = IKsuInterface.Stub.asInterface(serviceResult.first)
                packages = runCatching { iface.getPackages(0)?.list ?: emptyList() }.getOrDefault(emptyList())
                allowSet = if (nativeMgr) {
                    runCatching { Natives.allowList.toSet() }.getOrDefault(emptySet())
                } else {
                    runCatching { iface.allowList?.toSet() ?: emptySet() }.getOrDefault(kState.allowListUids)
                }
                if (!nativeMgr) {
                    // Precompute umount status inside RootService (uid=0) for non-root apps!
                    packages.forEach { pkg ->
                        val u = pkg.applicationInfo?.uid ?: return@forEach
                        if (u !in allowSet && !umountMap.containsKey(u)) {
                            umountMap[u] = runCatching { iface.uidShouldUmount(u) }.getOrDefault(false)
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    stopKsuService()
                }
            } else {
                packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
                allowSet = kState.allowListUids
            }

            apps = packages.mapNotNull { pkg ->
                val appInfo = pkg.applicationInfo ?: return@mapNotNull null
                if (pkg.packageName == ksuApp.packageName) return@mapNotNull null
                val uid = appInfo.uid
                val profile = if (nativeMgr) {
                    runCatching { Natives.getAppProfile(pkg.packageName, uid) }.getOrNull()
                } else {
                    Natives.Profile(
                        name = pkg.packageName,
                        currentUid = uid,
                        allowSu = uid in allowSet,
                        umountModules = umountMap[uid] ?: false
                    )
                }
                val umount = if (nativeMgr) {
                    if (profile?.allowSu == true) false else runCatching { Natives.uidShouldUmount(uid) }.getOrDefault(false)
                } else {
                    umountMap[uid] ?: false
                }
                AppInfo(
                    label = appInfo.loadLabel(pm).toString(),
                    packageInfo = pkg,
                    profile = profile,
                    shouldUmount = umount
                )
            }
            Log.i(TAG, "load cost: ${SystemClock.elapsedRealtime() - start}ms, count=${apps.size}")
            isRefreshing = false
        }
    }
}
