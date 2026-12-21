package me.weishu.kernelsu.ui.store

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.listModules
import org.json.JSONArray

class ModuleStoreViewModel : ViewModel() {

    var allModules by mutableStateOf<List<StoreModule>>(emptyList())
        private set

    var installedIds by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    var repos by mutableStateOf<List<StoreRepoConfig>>(ModuleStoreRepository.DEFAULT_REPOS)
        private set

    var search by mutableStateOf("")
    var selectedCategory by mutableStateOf(StoreCategory.ALL)
    var isLoading by mutableStateOf(false)
        private set
    var repoWarnings by mutableStateOf<List<String>>(emptyList())
        private set

    var activeDownloadId by mutableStateOf<String?>(null)
    var downloadStatusText by mutableStateOf("")
    var downloadProgress by mutableFloatStateOf(-1f)

    val filteredModules by derivedStateOf {
        val q = search.trim()
        allModules.filter { mod ->
            val catOk = when (selectedCategory) {
                StoreCategory.ALL -> true
                StoreCategory.INSTALLED -> installedIds.containsKey(mod.id.lowercase())
                else -> mod.category == selectedCategory
            }
            val searchOk = q.isEmpty() ||
                mod.name.contains(q, ignoreCase = true) ||
                mod.id.contains(q, ignoreCase = true) ||
                mod.author.contains(q, ignoreCase = true) ||
                mod.description.contains(q, ignoreCase = true)
            catOk && searchOk
        }
    }

    fun initialize(context: Context) {
        if (allModules.isNotEmpty() || isLoading) return
        repos = ModuleStoreRepository.loadRepos(context)
        refresh(context)
    }

    fun refresh(context: Context) {
        viewModelScope.launch {
            isLoading = true
            repos = ModuleStoreRepository.loadRepos(context)
            refreshInstalledMap()
            val (mods, warnings) = ModuleStoreRepository.fetchAllModules(repos)
            allModules = mods
            repoWarnings = warnings
            isLoading = false
        }
    }

    private suspend fun refreshInstalledMap() {
        val map = mutableMapOf<String, Int>()
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray(listModules())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").lowercase()
                    val vc = o.optInt("versionCode", 0)
                    if (id.isNotBlank()) map[id] = vc
                }
            }
        }
        installedIds = map
    }

    fun toggleRepo(context: Context, repoId: String, enabled: Boolean) {
        val updated = repos.map { if (it.id == repoId) it.copy(enabled = enabled) else it }
        repos = updated
        ModuleStoreRepository.saveRepos(context, updated)
        refresh(context)
    }

    fun addCustomRepo(context: Context, name: String, url: String) {
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) return
        val newRepo = StoreRepoConfig(
            id = "custom_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { trimmedUrl.substringAfter("://").substringBefore("/") },
            url = trimmedUrl,
            enabled = true,
            isBuiltIn = false
        )
        val updated = repos + newRepo
        repos = updated
        ModuleStoreRepository.saveRepos(context, updated)
        refresh(context)
    }

    fun removeCustomRepo(context: Context, repoId: String) {
        val updated = repos.filterNot { it.id == repoId && !it.isBuiltIn }
        repos = updated
        ModuleStoreRepository.saveRepos(context, updated)
        refresh(context)
    }

    fun isInstalled(mod: StoreModule): Boolean = installedIds.containsKey(mod.id.lowercase())

    fun hasUpdate(mod: StoreModule): Boolean {
        val localVc = installedIds[mod.id.lowercase()] ?: return false
        return mod.versionCode in 1..99998 && mod.versionCode > localVc
    }
}
