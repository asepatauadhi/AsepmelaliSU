package me.weishu.kernelsu.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.component.ExpressiveCard
import me.weishu.kernelsu.ui.component.ExpressivePillBadge
import me.weishu.kernelsu.ui.component.SearchAppBar
import me.weishu.kernelsu.ui.integrity.IntegrityEngine
import me.weishu.kernelsu.ui.store.ModuleStoreRepository
import me.weishu.kernelsu.ui.store.ModuleStoreViewModel
import me.weishu.kernelsu.ui.store.StoreCategory
import me.weishu.kernelsu.ui.store.StoreModule
import me.weishu.kernelsu.ui.theme.ExpressiveAmber
import me.weishu.kernelsu.ui.theme.ExpressiveAmberContainer
import me.weishu.kernelsu.ui.theme.ExpressiveMint
import me.weishu.kernelsu.ui.theme.ExpressiveMintContainer
import me.weishu.kernelsu.ui.theme.ExpressiveSlate
import me.weishu.kernelsu.ui.theme.ExpressiveSlateContainer
import me.weishu.kernelsu.ui.theme.StatusEmerald
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.LocalSnackbarHost

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun ModuleStoreScreen(navigator: DestinationsNavigator) {
    val vm = viewModel<ModuleStoreViewModel>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackBarHost = LocalSnackbarHost.current
    val uriHandler = LocalUriHandler.current
    val kernelState by AsepKernelState.state.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    var selectedModule by remember { mutableStateOf<StoreModule?>(null) }
    var showRepoManager by remember { mutableStateOf(false) }
    var showDirectUrlDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.initialize(context)
    }

    fun downloadAndFlash(mod: StoreModule) {
        if (!kernelState.isConnected) {
            scope.launch {
                snackBarHost.showSnackbar("Izinkan akses Root untuk AsepmelaliSU di KernelSU asli terlebih dahulu.")
            }
            return
        }
        scope.launch {
            vm.activeDownloadId = mod.id
            vm.downloadProgress = -1f
            try {
                if (mod.isBuiltInGuard) {
                    vm.downloadStatusText = "Menyiapkan paket ${mod.name}..."
                    val file = IntegrityEngine.buildOliveGuardModuleZip(context)
                    vm.activeDownloadId = null
                    selectedModule = null
                    navigator.navigate(
                        FlashScreenDestination(
                            FlashIt.FlashModuleFiles(
                                paths = listOf(file.absolutePath),
                                title = "Pasang ${mod.name}"
                            )
                        )
                    )
                    return@launch
                }

                var zipUrl = mod.zipUrl
                var displayVer = mod.version

                if (zipUrl.isBlank() && mod.githubRepo.isNotBlank()) {
                    vm.downloadStatusText = "Mencari rilis terbaru di GitHub (${mod.githubRepo})..."
                    val rel = ModuleStoreRepository.resolveLatestGithubReleaseZip(
                        repo = mod.githubRepo,
                        assetKeyword = mod.assetKeyword
                    )
                    if (rel == null) {
                        vm.activeDownloadId = null
                        snackBarHost.showSnackbar("Gagal mengambil rilis terbaru dari GitHub. Coba lagi nanti.")
                        return@launch
                    }
                    zipUrl = rel.downloadUrl
                    displayVer = rel.version
                }

                if (zipUrl.isBlank()) {
                    vm.activeDownloadId = null
                    snackBarHost.showSnackbar("URL unduhan modul tidak tersedia.")
                    return@launch
                }

                vm.downloadStatusText = "Mengunduh ${mod.name} ($displayVer)..."
                val res = ModuleStoreRepository.downloadModuleZip(
                    context = context,
                    url = zipUrl,
                    fileName = "${mod.id}_${displayVer}.zip",
                    onProgress = { p -> vm.downloadProgress = p }
                )
                vm.activeDownloadId = null
                vm.downloadProgress = -1f
                res.onSuccess { file ->
                    selectedModule = null
                    navigator.navigate(
                        FlashScreenDestination(
                            FlashIt.FlashModuleFiles(
                                paths = listOf(file.absolutePath),
                                title = "Pasang ${mod.name} ($displayVer)"
                            )
                        )
                    )
                }.onFailure { err ->
                    snackBarHost.showSnackbar("Gagal unduh: ${err.message}")
                }
            } catch (e: Throwable) {
                vm.activeDownloadId = null
                snackBarHost.showSnackbar("Error: ${e.message}")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SearchAppBar(
                title = {
                    Column {
                        Text("Module Store", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${vm.allModules.size} modul · ${vm.repos.count { it.enabled }} repo aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                searchText = vm.search,
                onSearchTextChange = { vm.search = it },
                onClearClick = { vm.search = "" },
                dropdownContent = {
                    IconButton(onClick = { showDirectUrlDialog = true }) {
                        Icon(Icons.Filled.Link, contentDescription = "Pasang dari URL ZIP")
                    }
                    IconButton(onClick = { showRepoManager = true }) {
                        Icon(Icons.Filled.Dns, contentDescription = "Kelola Repository")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackBarHost) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            isRefreshing = vm.isLoading,
            onRefresh = { vm.refresh(context) }
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Active download progress banner
                if (vm.activeDownloadId != null) {
                    item(key = "dl_banner") {
                        ExpressiveCard(
                            containerColor = ExpressiveMintContainer.copy(alpha = 0.7f),
                            borderColor = ExpressiveMint.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = vm.downloadStatusText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ExpressiveMint
                                )
                                if (vm.downloadProgress >= 0f) {
                                    LinearProgressIndicator(
                                        progress = { vm.downloadProgress },
                                        modifier = Modifier.fillMaxWidth().height(5.dp),
                                        color = ExpressiveMint
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(5.dp),
                                        color = ExpressiveMint
                                    )
                                }
                            }
                        }
                    }
                }

                // Category chips row
                item(key = "categories") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(StoreCategory.entries, key = { it.name }) { cat ->
                            val selected = vm.selectedCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = { vm.selectedCategory = cat },
                                label = {
                                    Text(
                                        text = cat.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(100.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        }
                    }
                }

                // Repo warning banner if any remote repo was unreachable
                if (vm.repoWarnings.isNotEmpty()) {
                    item(key = "repo_warnings") {
                        ExpressiveCard(
                            containerColor = ExpressiveAmberContainer.copy(alpha = 0.35f),
                            borderColor = ExpressiveAmber.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sebagian repo offline: ${vm.repoWarnings.joinToString(" · ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExpressiveAmber,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { vm.refresh(context) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = ExpressiveAmber)
                                }
                            }
                        }
                    }
                }

                if (vm.filteredModules.isEmpty() && !vm.isLoading) {
                    item(key = "empty_store") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Tidak ada modul yang cocok",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Coba kata kunci lain atau ubah kategori filter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = vm.filteredModules,
                        key = { it.id }
                    ) { mod ->
                        StoreModuleCard(
                            mod = mod,
                            isInstalled = vm.isInstalled(mod),
                            hasUpdate = vm.hasUpdate(mod),
                            isBusy = vm.activeDownloadId == mod.id,
                            onClick = { selectedModule = mod },
                            onInstall = { downloadAndFlash(mod) }
                        )
                    }
                }
            }
        }
    }

    // Module Detail Modal Bottom Sheet
    selectedModule?.let { mod ->
        ModalBottomSheet(
            onDismissRequest = { selectedModule = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressivePillBadge(
                        text = mod.category.label,
                        containerColor = ExpressiveSlateContainer,
                        contentColor = ExpressiveSlate
                    )
                    ExpressivePillBadge(
                        text = mod.repoName,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = mod.name,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "ID: ${mod.id} · Oleh ${mod.author} · ${mod.version}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpressiveMint
                )
                Text(
                    text = mod.description.ifBlank { "Modul KernelSU/Magisk dari ${mod.repoName}." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (mod.homepageUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(mod.homepageUrl) } },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sumber / GitHub")
                        }
                    }
                    Button(
                        onClick = { downloadAndFlash(mod) },
                        enabled = vm.activeDownloadId == null,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (vm.isInstalled(mod)) "Pasang / Update" else "Unduh & Pasang")
                    }
                }
            }
        }
    }

    // Custom Repo Manager Dialog
    if (showRepoManager) {
        var newName by remember { mutableStateOf("") }
        var newUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRepoManager = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Kelola Repository Store") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.repos.forEach { repo ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(repo.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    repo.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!repo.isBuiltIn) {
                                IconButton(onClick = { vm.removeCustomRepo(context, repo.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus")
                                }
                            }
                            Switch(
                                checked = repo.enabled,
                                onCheckedChange = { vm.toggleRepo(context, repo.id, it) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Tambah Repo Custom (MMRL / modules.json)", style = MaterialTheme.typography.labelMedium, color = ExpressiveMint)
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nama Repo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("URL modules.json (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = {
                            if (newUrl.trim().startsWith("http")) {
                                vm.addCustomRepo(context, newName, newUrl)
                                newName = ""
                                newUrl = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Repository")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRepoManager = false }) { Text("Tutup") }
            }
        )
    }

    // Direct ZIP URL Flash Dialog
    if (showDirectUrlDialog) {
        var zipUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDirectUrlDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Pasang Modul dari URL ZIP") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tempel tautan langsung berkas .zip modul KernelSU/Magisk untuk diunduh dan dipasang di Terminal Animasi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = zipUrl,
                        onValueChange = { zipUrl = it },
                        label = { Text("https://.../module.zip") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = zipUrl.trim()
                        if (url.startsWith("http")) {
                            showDirectUrlDialog = false
                            downloadAndFlash(
                                StoreModule(
                                    id = "direct_${System.currentTimeMillis()}",
                                    name = url.substringAfterLast("/").ifBlank { "Custom Module" },
                                    author = "Direct URL",
                                    version = "Custom",
                                    versionCode = 1,
                                    description = url,
                                    category = StoreCategory.TOOLS,
                                    repoName = "Direct URL",
                                    zipUrl = url
                                )
                            )
                        }
                    }
                ) { Text("Unduh & Pasang") }
            },
            dismissButton = {
                TextButton(onClick = { showDirectUrlDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun StoreModuleCard(
    mod: StoreModule,
    isInstalled: Boolean,
    hasUpdate: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    onInstall: () -> Unit
) {
    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = if (mod.featuredTag.isNotBlank()) ExpressiveMint.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(24.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (mod.featuredTag.isNotBlank()) {
                            ExpressivePillBadge(
                                text = mod.featuredTag,
                                containerColor = ExpressiveMintContainer,
                                contentColor = ExpressiveMint
                            )
                        }
                        if (isInstalled) {
                            ExpressivePillBadge(
                                text = if (hasUpdate) "UPDATE" else "TERPASANG",
                                containerColor = if (hasUpdate) ExpressiveAmberContainer else ExpressiveMintContainer.copy(alpha = 0.6f),
                                contentColor = if (hasUpdate) ExpressiveAmber else StatusEmerald,
                                icon = if (hasUpdate) Icons.Filled.SystemUpdateAlt else Icons.Filled.CheckCircle
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = mod.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${mod.author} · ${mod.version} · ${mod.repoName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(10.dp))

                FilledTonalButton(
                    onClick = onInstall,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = when {
                            isBusy -> "..."
                            hasUpdate -> "Update"
                            isInstalled -> "Re-flash"
                            else -> "Pasang"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (mod.description.isNotBlank()) {
                Text(
                    text = mod.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
