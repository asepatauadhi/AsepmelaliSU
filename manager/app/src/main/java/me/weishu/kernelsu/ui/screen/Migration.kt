package me.weishu.kernelsu.ui.screen

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.component.ExpressiveCard
import me.weishu.kernelsu.ui.component.ExpressivePillBadge
import me.weishu.kernelsu.ui.component.ExpressiveSectionHeader
import me.weishu.kernelsu.ui.migration.MigrationEngine
import me.weishu.kernelsu.ui.migration.MigrationSnapshot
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
fun MigrationScreen(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackBarHost = LocalSnackbarHost.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    var snapshot by remember { mutableStateOf(MigrationSnapshot()) }
    var isLoading by remember { mutableStateOf(true) }
    var progressLabel by remember { mutableStateOf<String?>(null) }
    val selectedModuleIds = remember { mutableStateMapOf<String, Boolean>() }
    val selectedBackupPaths = remember { mutableStateMapOf<String, Boolean>() }

    fun rescan(forceReconnect: Boolean = false) {
        scope.launch {
            isLoading = true
            if (forceReconnect) {
                AsepKernelState.refresh(forceReconnect = true)
            }
            val result = MigrationEngine.scan(context)
            snapshot = result
            selectedModuleIds.clear()
            result.modules.forEach { selectedModuleIds[it.id] = true }
            selectedBackupPaths.clear()
            result.backupZips.forEach { selectedBackupPaths[it.absolutePath] = true }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        rescan()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                title = {
                    Column {
                        Text("Migrasi KernelSU", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Pindah & Backup Modul ke AsepmelaliSU",
                            style = MaterialTheme.typography.labelSmall,
                            color = ExpressiveMint
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = dropUnlessResumed { navigator.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { rescan(forceReconnect = true) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Scan ulang")
                    }
                },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackBarHost) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isLoading || progressLabel != null) {
                item(key = "progress") {
                    ExpressiveCard(
                        containerColor = ExpressiveMintContainer.copy(alpha = 0.6f),
                        borderColor = ExpressiveMint.copy(alpha = 0.4f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = progressLabel ?: "Memindai KernelSU asli & /data/adb/modules...",
                                style = MaterialTheme.typography.titleSmall,
                                color = ExpressiveMint
                            )
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = ExpressiveMint
                            )
                        }
                    }
                }
            }

            // Visual Flow Hero Card
            item(key = "flow_hero") {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    borderColor = if (snapshot.hasRootBridge) StatusEmerald.copy(alpha = 0.4f) else ExpressiveAmber.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpressivePillBadge(
                                text = snapshot.originalKsuPkg ?: "KernelSU Asli",
                                containerColor = ExpressiveSlateContainer,
                                contentColor = ExpressiveSlate
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = ExpressiveMint,
                                modifier = Modifier.size(18.dp)
                            )
                            ExpressivePillBadge(
                                text = "AsepmelaliSU",
                                containerColor = ExpressiveMintContainer,
                                contentColor = ExpressiveMint,
                                pulsingDot = snapshot.hasRootBridge
                            )
                        }

                        if (snapshot.hasRootBridge) {
                            Text(
                                text = "Bridge Root Terhubung! (${snapshot.modules.size} modul terdeteksi)",
                                style = MaterialTheme.typography.titleMedium,
                                color = StatusEmerald
                            )
                            Text(
                                text = "Semua modul dari KernelSU asli di /data/adb/modules langsung terbaca aman. Kamu bisa sinkronisasi instan, backup ke ZIP portabel, atau restore batch lewat Terminal Animasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (snapshot.lastSyncedAt.isNotBlank()) {
                                Text(
                                    text = "Sinkronisasi terakhir: ${snapshot.lastSyncedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ExpressiveMint
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = ExpressiveAmber)
                                Text(
                                    text = "Langkah 1: Izinkan Root di KernelSU Asli",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ExpressiveAmber
                                )
                            }
                            Text(
                                text = "Karena AsepmelaliSU dipasang berdampingan agar signature kernel Redmi 8 tetap aman, buka KernelSU asli -> tab SuperUser -> aktifkan Root untuk \"AsepmelaliSU\" sekali saja.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val ok = MigrationEngine.launchOriginalKsu(context, snapshot.originalKsuPkg)
                                        if (!ok) {
                                            scope.launch {
                                                snackBarHost.showSnackbar("KernelSU asli tidak ditemukan di daftar aplikasi.")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buka KernelSU Asli")
                                }
                                OutlinedButton(
                                    onClick = { rescan(forceReconnect = true) },
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Cek Ulang")
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.hasRootBridge) {
                // Action Buttons for Live Sync & Export Backup ZIPs
                item(key = "migration_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    progressLabel = "Menyinkronkan seluruh modul ke AsepmelaliSU..."
                                    val res = MigrationEngine.syncLiveModules(context, snapshot.modules)
                                    progressLabel = null
                                    snackBarHost.showSnackbar(res.getOrElse { it.message ?: "Gagal" })
                                    rescan()
                                }
                            },
                            enabled = progressLabel == null && snapshot.modules.isNotEmpty(),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sinkron Instan")
                        }

                        FilledTonalButton(
                            onClick = {
                                val chosen = snapshot.modules.filter { selectedModuleIds[it.id] == true }
                                if (chosen.isEmpty()) {
                                    scope.launch { snackBarHost.showSnackbar("Pilih minimal 1 modul untuk di-backup.") }
                                    return@FilledTonalButton
                                }
                                scope.launch {
                                    progressLabel = "Memulai backup ZIP..."
                                    val res = MigrationEngine.backupSelectedModulesToZips(
                                        context = context,
                                        selected = chosen,
                                        onProgress = { msg -> progressLabel = msg }
                                    )
                                    progressLabel = null
                                    res.onSuccess { count ->
                                        snackBarHost.showSnackbar("Berhasil backup $count modul ke /sdcard/AsepmelaliSU/MigrationBackup/zips/")
                                        rescan()
                                    }.onFailure { err ->
                                        snackBarHost.showSnackbar("Backup gagal: ${err.message}")
                                    }
                                }
                            },
                            enabled = progressLabel == null && snapshot.modules.isNotEmpty(),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup ZIP")
                        }
                    }
                }

                // Detected Modules Checklist
                item(key = "mod_header") {
                    ExpressiveSectionHeader(
                        eyebrow = "TERDETEKSI DI /DATA/ADB/MODULES",
                        title = "Modul KernelSU Asli (${snapshot.modules.size})"
                    )
                }

                if (snapshot.modules.isEmpty()) {
                    item(key = "no_mods") {
                        ExpressiveCard {
                            Text(
                                text = "Belum ada modul terpasang di /data/adb/modules.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(snapshot.modules, key = { it.id }) { mod ->
                        val checked = selectedModuleIds[mod.id] ?: false
                        ExpressiveCard(
                            shape = RoundedCornerShape(20.dp),
                            onClick = { selectedModuleIds[mod.id] = !checked }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedModuleIds[mod.id] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mod.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${mod.version} · ${mod.author} · ${mod.sizeKb} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExpressivePillBadge(
                                    text = if (mod.enabled) "AKTIF" else "NONAKTIF",
                                    containerColor = if (mod.enabled) ExpressiveMintContainer else ExpressiveAmberContainer,
                                    contentColor = if (mod.enabled) StatusEmerald else ExpressiveAmber
                                )
                            }
                        }
                    }
                }

                // Backup Restore Section (Batch Re-flash via Animated Terminal)
                item(key = "backup_header") {
                    ExpressiveSectionHeader(
                        eyebrow = "/SDCARD/ASEPMELALISU/MIGRATIONBACKUP/ZIPS",
                        title = "Restore / Re-Flash Arsip (${snapshot.backupZips.size})"
                    )
                }

                if (snapshot.backupZips.isEmpty()) {
                    item(key = "no_backups") {
                        ExpressiveCard {
                            Text(
                                text = "Belum ada arsip ZIP backup. Tekan \"Backup ZIP\" di atas untuk mengemas semua modul aktif menjadi arsip flashable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(snapshot.backupZips, key = { it.absolutePath }) { zip ->
                        val checked = selectedBackupPaths[zip.absolutePath] ?: false
                        ExpressiveCard(
                            shape = RoundedCornerShape(20.dp),
                            onClick = { selectedBackupPaths[zip.absolutePath] = !checked }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedBackupPaths[zip.absolutePath] = it }
                                )
                                Icon(Icons.Filled.FolderZip, contentDescription = null, tint = ExpressiveMint)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(zip.fileName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${zip.sizeKb} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "restore_btn") {
                        Button(
                            onClick = {
                                val paths = snapshot.backupZips
                                    .filter { selectedBackupPaths[it.absolutePath] == true }
                                    .map { it.absolutePath }
                                if (paths.isEmpty()) {
                                    scope.launch { snackBarHost.showSnackbar("Pilih minimal 1 arsip backup ZIP.") }
                                    return@Button
                                }
                                navigator.navigate(
                                    FlashScreenDestination(
                                        FlashIt.FlashModuleFiles(
                                            paths = paths,
                                            title = "Restore Migrasi (${paths.size} modul)"
                                        )
                                    )
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Flash Batch Modul Terpilih (Terminal Animasi)")
                        }
                    }
                }
            }
        }
    }
}
