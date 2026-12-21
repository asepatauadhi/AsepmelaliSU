package me.weishu.kernelsu.ui.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.HanziToPinyin
import me.weishu.kernelsu.ui.util.listModules
import me.weishu.kernelsu.ui.util.overlayFsAvailable
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.util.Locale

class ModuleViewModel : ViewModel() {

    companion object {
        private const val TAG = "ModuleViewModel"
        private var modules by mutableStateOf<List<ModuleInfo>>(emptyList())
    }

    @Immutable
    data class ModuleInfo(
        val id: String,
        val name: String,
        val author: String,
        val version: String,
        val versionCode: Int,
        val description: String,
        val enabled: Boolean,
        val update: Boolean,
        val remove: Boolean,
        val updateJson: String,
        val hasWebUi: Boolean,
        val hasActionScript: Boolean,
    )

    data class ModuleUpdateInfo(
        val version: String,
        val versionCode: Int,
        val zipUrl: String,
        val changelog: String,
    )

    var isRefreshing by mutableStateOf(false)
        private set
    var search by mutableStateOf("")

    // Initialized without blocking main thread; updated asynchronously inside fetchModuleList()
    var isOverlayAvailable by mutableStateOf(true)
        private set

    var sortEnabledFirst by mutableStateOf(false)
    var sortActionFirst by mutableStateOf(false)

    val moduleList by derivedStateOf {
        val comparator = compareBy<ModuleInfo>(
            { if (sortEnabledFirst) !it.enabled else 0 },
            { if (sortActionFirst) !it.hasWebUi && !it.hasActionScript else 0 },
        ).thenBy(Collator.getInstance(Locale.getDefault()), ModuleInfo::id)
        modules.filter {
            it.id.contains(search, true) ||
                it.name.contains(search, true) ||
                HanziToPinyin.getInstance().toPinyinString(it.name).contains(search, true)
        }.sortedWith(comparator).also {
            isRefreshing = false
        }
    }

    var isNeedRefresh by mutableStateOf(false)
        private set

    fun markNeedRefresh() {
        isNeedRefresh = true
    }

    fun fetchModuleList() {
        viewModelScope.launch(Dispatchers.IO) {
            isRefreshing = true
            val oldModuleList = modules
            val start = SystemClock.elapsedRealtime()

            kotlin.runCatching {
                isOverlayAvailable = overlayFsAvailable()
                val result = listModules()
                val array = JSONArray(result)
                modules = (0 until array.length())
                    .asSequence()
                    .map { array.getJSONObject(it) }
                    .map { obj ->
                        ModuleInfo(
                            id = obj.getString("id"),
                            name = obj.optString("name", obj.getString("id")),
                            author = obj.optString("author", "Unknown"),
                            version = obj.optString("version", "Unknown"),
                            versionCode = obj.optInt("versionCode", 0),
                            description = obj.optString("description"),
                            enabled = obj.optBoolean("enabled", true),
                            update = obj.optBoolean("update", false),
                            remove = obj.optBoolean("remove", false),
                            updateJson = obj.optString("updateJson"),
                            hasWebUi = obj.optBoolean("web", false),
                            hasActionScript = obj.optBoolean("action", false)
                        )
                    }.toList()
                isNeedRefresh = false
                AsepKernelState.refreshAsync()
            }.onFailure { e ->
                Log.e(TAG, "fetchModuleList: ", e)
                isRefreshing = false
            }

            if (oldModuleList === modules) {
                isRefreshing = false
            }
            Log.i(TAG, "load cost: ${SystemClock.elapsedRealtime() - start}ms")
        }
    }

    fun checkUpdate(m: ModuleInfo): Triple<String, String, String> {
        val empty = Triple("", "", "")
        if (m.updateJson.isEmpty() || m.remove || m.update || !m.enabled) {
            return empty
        }
        val result = kotlin.runCatching {
            val response = ksuApp.okhttpClient.newCall(
                okhttp3.Request.Builder().url(m.updateJson).build()
            ).execute()
            if (response.isSuccessful) response.body?.string() ?: "" else ""
        }.getOrDefault("")

        if (result.isEmpty()) return empty
        val updateJson = kotlin.runCatching { JSONObject(result) }.getOrNull() ?: return empty

        val version = updateJson.optString("version", "")
        val versionCode = updateJson.optInt("versionCode", 0)
        val zipUrl = updateJson.optString("zipUrl", "")
        val changelog = updateJson.optString("changelog", "")
        if (versionCode <= m.versionCode || zipUrl.isEmpty()) return empty

        return Triple(zipUrl, version, changelog)
    }
}
