package me.weishu.kernelsu.ui.store

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object ModuleStoreRepository {
    private const val TAG = "AsepModuleStore"
    private const val PREF_NAME = "asepmelali_store_repos"
    private const val KEY_REPOS_JSON = "repos_json"

    val DEFAULT_REPOS = listOf(
        StoreRepoConfig(
            id = "asep_curated",
            name = "AsepmelaliSU Curated & Redmi 8",
            url = "builtin://asepmelali-curated",
            enabled = true,
            isBuiltIn = true
        ),
        StoreRepoConfig(
            id = "alt_repo",
            name = "Magisk-Modules-Alt-Repo",
            url = "https://magisk-modules-alt-repo.github.io/json/modules.json",
            enabled = true,
            isBuiltIn = true
        ),
        StoreRepoConfig(
            id = "mmrl_gmr",
            name = "MMRL Community Repo",
            url = "https://gr.dergoogler.com/gmr/json/modules.json",
            enabled = true,
            isBuiltIn = true
        )
    )

    fun curatedModules(): List<StoreModule> = listOf(
        StoreModule(
            id = "asepmelali_olive_pif_guard",
            name = "AsepmelaliSU Redmi 8 Anti-Leak Guard",
            author = "AsepmelaliSU",
            version = "v1.2",
            versionCode = 120,
            description = "Modul bawaan khusus Redmi 8 (olive / 4.9) & Android 11+. Menutup kebocoran bootloader unlocked, verifiedbootstate, debuggable, dan test-keys agar root tidak bocor ke Play Integrity & m-Banking.",
            category = StoreCategory.REDMI8,
            repoName = "AsepmelaliSU Curated",
            isBuiltInGuard = true,
            featuredTag = "KHUSUS REDMI 8"
        ),
        StoreModule(
            id = "playintegrityfix",
            name = "PlayIntegrityFork (osm0sis)",
            author = "osm0sis",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Fork terbaik Play Integrity Fix untuk KernelSU. Mendukung custom.pif.json, autopif2, dan bekerja sangat stabil di Android 11 / Redmi 8 untuk lulus BASIC & DEVICE integrity.",
            category = StoreCategory.INTEGRITY,
            repoName = "GitHub Releases",
            githubRepo = "osm0sis/PlayIntegrityFork",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/osm0sis/PlayIntegrityFork",
            featuredTag = "WAJIB PIF"
        ),
        StoreModule(
            id = "rezygisk",
            name = "ReZygisk",
            author = "PerformanC",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Implementasi Zygisk open-source modern & ringan untuk KernelSU. Sangat stabil pada kernel non-GKI 4.9 (seperti LOLZ Redmi 8) tanpa bloatware.",
            category = StoreCategory.ZYGISK,
            repoName = "GitHub Releases",
            githubRepo = "PerformanC/ReZygisk",
            assetKeyword = "release",
            homepageUrl = "https://github.com/PerformanC/ReZygisk",
            featuredTag = "RINGAN 4.9"
        ),
        StoreModule(
            id = "tricky_store",
            name = "TrickyStore",
            author = "5ec1cff",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Memodifikasi sertifikat rantai kunci Android Keystore untuk bypass deteksi bootloader unlocked & mendukung Strong/Device Integrity bersama PlayIntegrityFork.",
            category = StoreCategory.INTEGRITY,
            repoName = "GitHub Releases",
            githubRepo = "5ec1cff/TrickyStore",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/5ec1cff/TrickyStore",
            featuredTag = "STRONG / BANK"
        ),
        StoreModule(
            id = "zygisk-assistant",
            name = "Zygisk Assistant",
            author = "snake-4",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Modul Zygisk open-source untuk menyembunyikan root, mount KernelSU, dan jejak Zygisk dari aplikasi m-Banking, e-Wallet, dan anti-cheat game.",
            category = StoreCategory.ZYGISK,
            repoName = "GitHub Releases",
            githubRepo = "snake-4/Zygisk-Assistant",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/snake-4/Zygisk-Assistant",
            featuredTag = "HIDE ROOT"
        ),
        StoreModule(
            id = "zygisk_lsposed",
            name = "LSPosed (JingMatrix)",
            author = "JingMatrix",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Framework Xposed modern yang aktif dirawat (Android 8.1 – 15). Diperlukan untuk modul Xposed seperti CorePatch, HideMyApplist, dll.",
            category = StoreCategory.ZYGISK,
            repoName = "GitHub Releases",
            githubRepo = "JingMatrix/LSPosed",
            assetKeyword = "zygisk",
            homepageUrl = "https://github.com/JingMatrix/LSPosed",
            featuredTag = "XPOSED"
        ),
        StoreModule(
            id = "bindhosts",
            name = "Bindhosts (AdBlock Systemless)",
            author = "backslashxx",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Pemblokir iklan berbasis hosts systemless khusus KernelSU & APatch dengan WebUI bawaan, tanpa perlu mount overlay yang membocorkan root.",
            category = StoreCategory.SYSTEM,
            repoName = "GitHub Releases",
            githubRepo = "backslashxx/bindhosts",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/backslashxx/bindhosts",
            featuredTag = "ADBLOCK"
        ),
        StoreModule(
            id = "zygisk-detach",
            name = "Zygisk Detach",
            author = "j-hc",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Memisahkan aplikasi modifikasi dari pembaruan otomatis Google Play Store tanpa konflik.",
            category = StoreCategory.TOOLS,
            repoName = "GitHub Releases",
            githubRepo = "j-hc/zygisk-detach",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/j-hc/zygisk-detach"
        ),
        StoreModule(
            id = "bcr",
            name = "BCR (Basic Call Recorder)",
            author = "chenxiaolong",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Perekam panggilan telepon systemless berkualitas tinggi untuk Android 9 – 15 tanpa bloatware.",
            category = StoreCategory.TOOLS,
            repoName = "GitHub Releases",
            githubRepo = "chenxiaolong/BCR",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/chenxiaolong/BCR"
        ),
        StoreModule(
            id = "playcurlNEXT",
            name = "PlayCurlNEXT (Auto PIF)",
            author = "daboynb",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Memperbarui fingerprint Play Integrity (pif.json) secara otomatis via action.sh setiap kali Google mencabut fingerprint lama.",
            category = StoreCategory.INTEGRITY,
            repoName = "GitHub Releases",
            githubRepo = "daboynb/PlayIntegrityNEXT",
            assetKeyword = "playcurl",
            homepageUrl = "https://github.com/daboynb/PlayIntegrityNEXT"
        ),
        StoreModule(
            id = "encore",
            name = "Encore Tweaks (Gaming Perf)",
            author = "Rem01Gaming",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Optimasi CPU/GPU/Thermal & mode gaming otomatis untuk meningkatkan kestabilan FPS di perangkat Snapdragon (jangan digabung dengan Olive Gaming Pack).",
            category = StoreCategory.REDMI8,
            repoName = "GitHub Releases",
            githubRepo = "Rem01Gaming/encore",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/Rem01Gaming/encore",
            featuredTag = "GAMING"
        ),
        StoreModule(
            id = "systemless-hosts-KernelSU-module",
            name = "Systemless Hosts KernelSU",
            author = "Symbuzzer",
            version = "Latest GitHub",
            versionCode = 99999,
            description = "Mengaktifkan dukungan /system/etc/hosts systemless untuk AdAway di KernelSU.",
            category = StoreCategory.SYSTEM,
            repoName = "GitHub Releases",
            githubRepo = "Symbuzzer/Systemless-Hosts-KernelSU-module",
            assetKeyword = ".zip",
            homepageUrl = "https://github.com/Symbuzzer/Systemless-Hosts-KernelSU-module"
        )
    )

    fun loadRepos(context: Context): List<StoreRepoConfig> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_REPOS_JSON, null) ?: return DEFAULT_REPOS
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<StoreRepoConfig>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list += StoreRepoConfig(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    url = o.getString("url"),
                    enabled = o.optBoolean("enabled", true),
                    isBuiltIn = o.optBoolean("isBuiltIn", false)
                )
            }
            if (list.isEmpty()) DEFAULT_REPOS else list
        }.getOrDefault(DEFAULT_REPOS)
    }

    fun saveRepos(context: Context, repos: List<StoreRepoConfig>) {
        val arr = JSONArray()
        repos.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("url", r.url)
                    put("enabled", r.enabled)
                    put("isBuiltIn", r.isBuiltIn)
                }
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REPOS_JSON, arr.toString())
            .apply()
    }

    suspend fun fetchAllModules(repos: List<StoreRepoConfig>): Pair<List<StoreModule>, List<String>> =
        withContext(Dispatchers.IO) {
            val warnings = mutableListOf<String>()
            val combined = LinkedHashMap<String, StoreModule>()

            if (repos.any { it.id == "asep_curated" && it.enabled }) {
                curatedModules().forEach { combined[it.id.lowercase()] = it }
            }

            val remoteRepos = repos.filter { it.enabled && !it.url.startsWith("builtin://") }
            val results = coroutineScope {
                remoteRepos.map { repo ->
                    async {
                        repo to fetchRemoteRepo(repo)
                    }
                }.awaitAll()
            }

            for ((repo, result) in results) {
                result.onSuccess { mods ->
                    mods.forEach { m ->
                        val key = m.id.lowercase()
                        if (!combined.containsKey(key)) {
                            combined[key] = m
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Repo ${repo.name} failed: ${err.message}")
                    warnings += "${repo.name}: gagal dimuat"
                }
            }

            combined.values.toList() to warnings
        }

    private fun fetchRemoteRepo(repo: StoreRepoConfig): Result<List<StoreModule>> = runCatching {
        val req = Request.Builder().url(repo.url).build()
        val body = ksuApp.okhttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string() ?: error("Empty body")
        }

        val trimmed = body.trim()
        val array: JSONArray = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArray("modules") ?: JSONArray()
        }

        val out = mutableListOf<StoreModule>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            val name = o.optString("name").ifBlank { id }
            val author = o.optString("author").ifBlank { "Community" }
            val desc = o.optString("description")
            val version = o.optString("version").ifBlank {
                o.optJSONArray("versions")?.optJSONObject(0)?.optString("version") ?: "latest"
            }
            val versionCode = o.optInt("versionCode", 1)

            // Support Magisk-Modules-Alt-Repo + MMRL schema variations
            var zipUrl = o.optString("zipUrl").ifBlank { o.optString("zip_url") }
            if (zipUrl.isBlank()) {
                val versionsArr = o.optJSONArray("versions")
                if (versionsArr != null && versionsArr.length() > 0) {
                    val latestV = versionsArr.optJSONObject(versionsArr.length() - 1)
                        ?: versionsArr.optJSONObject(0)
                    zipUrl = latestV?.optString("zipUrl").orEmpty()
                }
            }
            val track = o.optJSONObject("track")
            val homepage = o.optString("homepage")
                .ifBlank { o.optString("source") }
                .ifBlank { track?.optString("source").orEmpty() }

            if (zipUrl.isBlank() && homepage.contains("github.com/")) {
                val gh = homepage.substringAfter("github.com/").trimEnd('/').removeSuffix(".git")
                if (gh.count { it == '/' } == 1) {
                    out += StoreModule(
                        id = id,
                        name = name,
                        author = author,
                        version = version,
                        versionCode = versionCode,
                        description = desc,
                        category = guessCategory(id, name, desc),
                        repoName = repo.name,
                        githubRepo = gh,
                        homepageUrl = homepage
                    )
                    continue
                }
            }

            if (zipUrl.isNotBlank()) {
                out += StoreModule(
                    id = id,
                    name = name,
                    author = author,
                    version = version,
                    versionCode = versionCode,
                    description = desc,
                    category = guessCategory(id, name, desc),
                    repoName = repo.name,
                    zipUrl = zipUrl,
                    homepageUrl = homepage
                )
            }
        }
        out
    }

    private fun guessCategory(id: String, name: String, desc: String): StoreCategory {
        val text = "$id $name $desc".lowercase()
        return when {
            text.contains("integrity") || text.contains("safetynet") || text.contains("tricky") || text.contains("pif") ->
                StoreCategory.INTEGRITY
            text.contains("zygisk") || text.contains("lsposed") || text.contains("shamiko") || text.contains("hide") ->
                StoreCategory.ZYGISK
            text.contains("gaming") || text.contains("fps") || text.contains("thermal") || text.contains("perf") || text.contains("olive") ->
                StoreCategory.REDMI8
            text.contains("hosts") || text.contains("font") || text.contains("audio") || text.contains("viper") || text.contains("dolby") || text.contains("busybox") ->
                StoreCategory.SYSTEM
            else -> StoreCategory.TOOLS
        }
    }

    suspend fun resolveLatestGithubReleaseZip(
        repo: String,
        assetKeyword: String = ".zip"
    ): ResolvedRelease? = withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = "https://api.github.com/repos/$repo/releases/latest"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .build()
            ksuApp.okhttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string() ?: return@runCatching null)
                val tag = json.optString("tag_name", "latest")
                val notes = json.optString("body", "")
                val assets = json.optJSONArray("assets") ?: return@runCatching null

                val zipAssets = mutableListOf<JSONObject>()
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val n = a.optString("name", "")
                    if (n.endsWith(".zip", ignoreCase = true)) {
                        zipAssets += a
                    }
                }
                if (zipAssets.isEmpty()) return@runCatching null

                // Prefer release / arm64 / keyword match over debug builds
                val chosen = zipAssets.firstOrNull {
                    val n = it.optString("name").lowercase()
                    n.contains(assetKeyword.lowercase()) && !n.contains("debug") && !n.contains("x86")
                } ?: zipAssets.firstOrNull {
                    val n = it.optString("name").lowercase()
                    !n.contains("debug") && !n.contains("x86")
                } ?: zipAssets.first()

                ResolvedRelease(
                    version = tag,
                    downloadUrl = chosen.getString("browser_download_url"),
                    sizeBytes = chosen.optLong("size", 0L),
                    releaseNotes = notes
                )
            }
        }.getOrNull()
    }

    suspend fun downloadModuleZip(
        context: Context,
        url: String,
        fileName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(context.cacheDir, "store_$cleanName")
            if (dest.exists()) dest.delete()

            val req = Request.Builder().url(url).build()
            ksuApp.okhttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} saat mengunduh")
                val body = resp.body ?: error("Respon kosong")
                val total = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(dest).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
            if (!dest.exists() || dest.length() < 128L) {
                error("File ZIP unduhan korup atau kosong")
            }
            onProgress(1f)
            dest
        }
    }
}
