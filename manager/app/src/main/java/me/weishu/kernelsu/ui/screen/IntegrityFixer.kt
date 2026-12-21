package me.weishu.kernelsu.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.component.ConfirmResult
import me.weishu.kernelsu.ui.component.ExpressiveCard
import me.weishu.kernelsu.ui.component.ExpressivePillBadge
import me.weishu.kernelsu.ui.component.ExpressiveSectionHeader
import me.weishu.kernelsu.ui.component.rememberConfirmDialog
import me.weishu.kernelsu.ui.integrity.AuditSeverity
import me.weishu.kernelsu.ui.integrity.IntegrityAuditReport
import me.weishu.kernelsu.ui.integrity.IntegrityCheckItem
import me.weishu.kernelsu.ui.integrity.IntegrityEngine
import me.weishu.kernelsu.ui.integrity.RecommendedIntegrityModule
import me.weishu.kernelsu.ui.store.ModuleStoreRepository
import me.weishu.kernelsu.ui.theme.ExpressiveAmber
import me.weishu.kernelsu.ui.theme.ExpressiveAmberContainer
import me.weishu.kernelsu.ui.theme.ExpressiveCoral
import me.weishu.kernelsu.ui.theme.ExpressiveCoralContainer
import me.weishu.kernelsu.ui.theme.ExpressiveMint
import me.weishu.kernelsu.ui.theme.ExpressiveMintContainer
import me.weishu.kernelsu.ui.theme.ExpressiveSlate
import me.weishu.kernelsu.ui.theme.ExpressiveSlateContainer
import me.weishu.kernelsu.ui.theme.StatusAmber
import me.weishu.kernelsu.ui.theme.StatusCoral
import me.weishu.kernelsu.ui.theme.StatusEmerald
import me.weishu.kernelsu.ui.util.LocalSnackbarHost

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun IntegrityFixerScreen(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackBarHost = LocalSnackbarHost.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val confirmDialog = rememberConfirmDialog()

    var report by remember { mutableStateOf<IntegrityAuditReport?>(null) }
    var isScanning by remember { mutableStateOf(true) }
    var busyLabel by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(-1f) }

    fun rescan() {
        scope.launch {
            isScanning = true
            report = IntegrityEngine.runFullAudit()
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        rescan()
    }

    val currentReport = report
    val recommendedStack = remember(currentReport) {
        currentReport?.let { IntegrityEngine.getRecommendedStack(it) } ?: emptyList()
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
                        Text(
                            text = "Play Integrity Fixer",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (currentReport?.isRedmi8Olive == true) "Profil Redmi 8 (olive) · Anti-Leak" else "Audit & Anti-Root-Leak Engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { if (!isScanning) rescan() },
                        enabled = !isScanning
                    ) {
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Busy / Download progress banner
            if (busyLabel != null) {
                item(key = "busy_banner") {
                    ExpressiveCard(
                        containerColor = ExpressiveMintContainer.copy(alpha = 0.65f),
                        borderColor = ExpressiveMint.copy(alpha = 0.4f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = busyLabel ?: "",
                                style = MaterialTheme.typography.titleSmall,
                                color = ExpressiveMint
                            )
                            if (downloadProgress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress },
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

            // Hero Shield Score Card
            item(key = "hero_score") {
                IntegrityScoreHeroCard(
                    report = currentReport,
                    isScanning = isScanning,
                    onRescan = { rescan() }
                )
            }

            // Redmi 8 Olive Special Guard Card
            if (currentReport != null) {
                item(key = "olive_guard_action") {
                    ExpressiveCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        borderColor = ExpressiveMint.copy(alpha = 0.35f)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = ExpressiveMint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (currentReport.isRedmi8Olive)
                                            "Redmi 8 (olive) Anti-Leak Guard"
                                        else
                                            "Asepmelali Anti-Leak Bootloader Guard",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Samar status Bootloader unlocked, verifiedbootstate=green, release-keys & warranty_bit otomatis via resetprop.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        busyLabel = "Membuat paket modul AsepmelaliSU Anti-Leak Guard..."
                                        val zip = IntegrityEngine.buildOliveGuardModuleZip(context)
                                        busyLabel = null
                                        navigator.navigate(
                                            FlashScreenDestination(
                                                FlashIt.FlashModuleFiles(
                                                    paths = listOf(zip.absolutePath),
                                                    title = "Pasang Redmi 8 Anti-Leak Guard"
                                                )
                                            )
                                        )
                                    }
                                },
                                enabled = currentReport.rootReady && busyLabel == null,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (currentReport.hasOliveGuardModule)
                                        "Pasang Ulang / Update Modul Anti-Leak Guard"
                                    else
                                        "Pasang Modul Anti-Leak Guard (1-Klik)"
                                )
                            }
                        }
                    }
                }

                // Quick 1-Tap Tools Grid
                item(key = "quick_tools") {
                    ExpressiveSectionHeader(
                        eyebrow = "PERBAIKAN CEPAT",
                        title = "Aksi Anti-Bocor Root"
                    )
                }

                item(key = "quick_tools_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickFixTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Filled.Fingerprint,
                                title = "Update PIF JSON",
                                subtitle = "Ambil fingerprint certified terbaru",
                                accent = ExpressiveMint,
                                enabled = currentReport.rootReady && busyLabel == null,
                                onClick = {
                                    scope.launch {
                                        busyLabel = "Mengunduh & memasang pif.json terbaru..."
                                        val res = IntegrityEngine.fetchAndApplyPifJson()
                                        busyLabel = null
                                        snackBarHost.showSnackbar(res.getOrElse { it.message ?: "Gagal" })
                                        rescan()
                                    }
                                }
                            )
                            QuickFixTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Filled.Security,
                                title = "Target Banking",
                                subtitle = "Auto target.txt TrickyStore + GMS",
                                accent = ExpressiveSlate,
                                enabled = currentReport.rootReady && busyLabel == null,
                                onClick = {
                                    scope.launch {
                                        busyLabel = "Memindai m-Banking, e-Wallet & GMS..."
                                        val res = IntegrityEngine.configureTrickyStoreTargets()
                                        busyLabel = null
                                        snackBarHost.showSnackbar(res.getOrElse { it.message ?: "Gagal" })
                                        rescan()
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickFixTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Filled.CleaningServices,
                                title = "Reset Cache GMS",
                                subtitle = "Refresh verdict Play Store & GMS",
                                accent = ExpressiveAmber,
                                enabled = currentReport.rootReady && busyLabel == null,
                                onClick = {
                                    scope.launch {
                                        busyLabel = "Membersihkan cache Play Services..."
                                        val res = IntegrityEngine.clearPlayServicesAttestationCache()
                                        busyLabel = null
                                        snackBarHost.showSnackbar(res.getOrElse { it.message ?: "Gagal" })
                                    }
                                }
                            )
                            QuickFixTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Filled.DeleteSweep,
                                title = "Hapus Jejak Folder",
                                subtitle = if (currentReport.leakedFolders.isEmpty()) "Storage sudah bersih" else "${currentReport.leakedFolders.size} folder terdeteksi",
                                accent = if (currentReport.leakedFolders.isEmpty()) StatusEmerald else ExpressiveCoral,
                                enabled = currentReport.rootReady && currentReport.leakedFolders.isNotEmpty() && busyLabel == null,
                                onClick = {
                                    scope.launch {
                                        val r = confirmDialog.awaitConfirm(
                                            title = "Bersihkan Folder Jejak Root?",
                                            content = "Folder berikut akan dihapus agar tidak terdeteksi aplikasi bank / game:\n\n${currentReport.leakedFolders.joinToString("\n")}"
                                        )
                                        if (r == ConfirmResult.Confirmed) {
                                            busyLabel = "Menghapus folder jejak..."
                                            val res = IntegrityEngine.cleanLeakedStorageFolders(currentReport.leakedFolders)
                                            busyLabel = null
                                            snackBarHost.showSnackbar(res.getOrElse { it.message ?: "Gagal" })
                                            rescan()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Recommended Integrity Module Stack (1-Tap Live Download -> Animated Terminal)
                item(key = "stack_header") {
                    ExpressiveSectionHeader(
                        eyebrow = "STACK REKOMENDASI REDMI 8",
                        title = "Modul Play Integrity Wajib"
                    )
                }

                items(recommendedStack, key = { it.id }) { mod ->
                    RecommendedStackCard(
                        mod = mod,
                        enabled = currentReport.rootReady && busyLabel == null,
                        onInstall = {
                            scope.launch {
                                busyLabel = "Mencari rilis terbaru ${mod.name} di GitHub..."
                                downloadProgress = -1f
                                val resolved = ModuleStoreRepository.resolveLatestGithubReleaseZip(
                                    repo = mod.githubRepo,
                                    assetKeyword = mod.assetKeyword
                                )
                                if (resolved == null) {
                                    busyLabel = null
                                    snackBarHost.showSnackbar("Gagal menemukan rilis ZIP ${mod.name}. Coba lagi atau buka tab Store.")
                                    return@launch
                                }
                                busyLabel = "Mengunduh ${mod.name} (${resolved.version})..."
                                val downloaded = ModuleStoreRepository.downloadModuleZip(
                                    context = context,
                                    url = resolved.downloadUrl,
                                    fileName = "${mod.id}_${resolved.version}.zip",
                                    onProgress = { p -> downloadProgress = p }
                                )
                                busyLabel = null
                                downloadProgress = -1f
                                downloaded.onSuccess { file ->
                                    navigator.navigate(
                                        FlashScreenDestination(
                                            FlashIt.FlashModuleFiles(
                                                paths = listOf(file.absolutePath),
                                                title = "Pasang ${mod.name} ${resolved.version}"
                                            )
                                        )
                                    )
                                }.onFailure { err ->
                                    snackBarHost.showSnackbar("Gagal mengunduh ${mod.name}: ${err.message}")
                                }
                            }
                        }
                    )
                }

                // Detailed Audit Checklist
                item(key = "audit_header") {
                    ExpressiveSectionHeader(
                        eyebrow = "DIAGNOSTIK LIVE",
                        title = "Checklist Keamanan (${currentReport.checks.size})"
                    )
                }

                items(currentReport.checks, key = { it.id }) { item ->
                    AuditCheckCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun IntegrityScoreHeroCard(
    report: IntegrityAuditReport?,
    isScanning: Boolean,
    onRescan: () -> Unit
) {
    val targetScore = report?.score ?: 0
    val animatedScore by animateIntAsState(
        targetValue = targetScore,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "scoreInt"
    )
    val animatedSweep by animateFloatAsState(
        targetValue = (targetScore / 100f) * 360f,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "scoreSweep"
    )
    val ringColor = when {
        targetScore >= 80 -> StatusEmerald
        targetScore >= 50 -> StatusAmber
        else -> StatusCoral
    }

    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = ringColor.copy(alpha = 0.4f),
        shape = RoundedCornerShape(28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier.size(90.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isScanning && report == null) {
                    CircularProgressIndicator(color = ExpressiveMint)
                } else {
                    Canvas(modifier = Modifier.size(86.dp)) {
                        drawArc(
                            color = Color(0xFF232B38),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$animatedScore%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ringColor
                        )
                        Text(
                            text = "SHIELD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val statusBadge = when {
                    report == null -> "MEMINDAI..."
                    !report.rootReady -> "BUTUH ROOT BRIDGE"
                    report.score >= 85 -> "PROTEKSI KUAT"
                    report.score >= 55 -> "PERLU OPTIMASI"
                    else -> "ROOT RENTAN BOCOR"
                }
                ExpressivePillBadge(
                    text = statusBadge,
                    containerColor = ringColor.copy(alpha = 0.16f),
                    contentColor = ringColor,
                    pulsingDot = true
                )
                Text(
                    text = report?.deviceSummary ?: "Memeriksa perangkat & properti bootloader...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(visible = report != null) {
                    Text(
                        text = "PIF: ${report?.activePifModel ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ExpressiveMint
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickFixTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    ExpressiveCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = accent.copy(alpha = if (enabled) 0.30f else 0.12f),
        shape = RoundedCornerShape(22.dp),
        onClick = if (enabled) onClick else null
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecommendedStackCard(
    mod: RecommendedIntegrityModule,
    enabled: Boolean,
    onInstall: () -> Unit
) {
    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (mod.installed) Icons.Filled.VerifiedUser else Icons.Filled.Shield,
                contentDescription = null,
                tint = if (mod.installed) StatusEmerald else ExpressiveMint,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(mod.name, style = MaterialTheme.typography.titleSmall)
                    if (mod.installed) {
                        ExpressivePillBadge(
                            text = "AKTIF",
                            containerColor = ExpressiveMintContainer,
                            contentColor = StatusEmerald
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = mod.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onInstall,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (mod.installed) "Update" else "Pasang", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AuditCheckCard(item: IntegrityCheckItem) {
    val (icon, tint, bg) = when (item.severity) {
        AuditSeverity.PASS -> Triple(Icons.Filled.CheckCircle, StatusEmerald, ExpressiveMintContainer.copy(alpha = 0.22f))
        AuditSeverity.WARN -> Triple(Icons.Filled.Warning, StatusAmber, ExpressiveAmberContainer.copy(alpha = 0.30f))
        AuditSeverity.FAIL -> Triple(Icons.Filled.Error, StatusCoral, ExpressiveCoralContainer.copy(alpha = 0.32f))
    }

    ExpressiveCard(
        containerColor = bg,
        borderColor = tint.copy(alpha = 0.3f),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
