package me.weishu.kernelsu.ui.store

import androidx.compose.runtime.Immutable

enum class StoreCategory(val label: String) {
    ALL("Semua"),
    INTEGRITY("Play Integrity"),
    REDMI8("Redmi 8 & Perf"),
    ZYGISK("Zygisk & Hide"),
    SYSTEM("Sistem"),
    TOOLS("Utilitas"),
    INSTALLED("Terpasang")
}

@Immutable
data class StoreRepoConfig(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

@Immutable
data class StoreModule(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val versionCode: Int,
    val description: String,
    val category: StoreCategory,
    val repoName: String,
    val zipUrl: String = "",
    val githubRepo: String = "",
    val assetKeyword: String = ".zip",
    val homepageUrl: String = "",
    val isBuiltInGuard: Boolean = false,
    val featuredTag: String = ""
)

@Immutable
data class ResolvedRelease(
    val version: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
    val releaseNotes: String = ""
)
