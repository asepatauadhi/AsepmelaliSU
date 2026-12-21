package me.weishu.kernelsu.ui.screen

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.InstallScreenDestination
import com.ramcosta.composedestinations.generated.destinations.IntegrityFixerScreenDestination
import com.ramcosta.composedestinations.generated.destinations.MigrationScreenDestination
import com.ramcosta.composedestinations.generated.destinations.ModuleScreenDestination
import com.ramcosta.composedestinations.generated.destinations.ModuleStoreScreenDestination
import com.ramcosta.composedestinations.generated.destinations.SettingScreenDestination
import com.ramcosta.composedestinations.generated.destinations.SuperUserScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.KernelVersion
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.ExpressiveCard
import me.weishu.kernelsu.ui.component.ExpressivePillBadge
import me.weishu.kernelsu.ui.component.ExpressiveSectionHeader
import me.weishu.kernelsu.ui.migration.MigrationEngine
import me.weishu.kernelsu.ui.theme.ExpressiveAmber
import me.weishu.kernelsu.ui.theme.ExpressiveAmberContainer
import me.weishu.kernelsu.ui.theme.ExpressiveCoral
import me.weishu.kernelsu.ui.theme.ExpressiveCoralContainer
import me.weishu.kernelsu.ui.theme.ExpressiveMint
import me.weishu.kernelsu.ui.theme.ExpressiveMintContainer
import me.weishu.kernelsu.ui.theme.ExpressiveSlate
import me.weishu.kernelsu.ui.theme.ExpressiveSlateContainer
import me.weishu.kernelsu.ui.theme.StatusEmerald
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.KernelSnapshot
import me.weishu.kernelsu.ui.util.getSELinuxStatus
import me.weishu.kernelsu.ui.util.reboot

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>(start = true)
@Composable
fun HomeScreen(navigator: DestinationsNavigator) {
    val state by AsepKernelState.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    LaunchedEffect(Unit) {
        if (state.isLoading) {
            AsepKernelState.refreshAsync()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HomeTopBar(
                kernelVersion = state.kernelVersion,
                isConnected = state.isConnected,
                onRefreshClick = { AsepKernelState.refreshAsync(forceReconnect = true) },
                onInstallClick = { navigator.navigate(InstallScreenDestination) },
                onSettingsClick = { navigator.navigate(SettingScreenDestination) },
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Status Card
            item(key = "status_hero") {
                ExpressiveStatusHeroCard(
                    state = state,
                    onOpenOriginalKsu = {
                        MigrationEngine.launchOriginalKsu(context, state.detectedOriginalKsuPkg)
                    },
                    onRetryBridge = {
                        AsepKernelState.refreshAsync(forceReconnect = true)
                    },
                    onInstallClick = {
                        if (state.kernelVersion.isGKI()) {
                            navigator.navigate(InstallScreenDestination)
                        }
                    }
                )
            }

            // Warning if kernel version too old
            if (state.isNativeManager && state.ksuVersion != null && state.ksuVersion!! < Natives.MINIMAL_SUPPORTED_KERNEL) {
                item(key = "warn_kernel") {
                    WarningCard(
                        message = stringResource(
                            id = R.string.require_kernel_version
                        ).format(state.ksuVersion, Natives.MINIMAL_SUPPORTED_KERNEL),
                        color = ExpressiveCoralContainer
                    )
                }
            }

            // Bento 2-Column Live Metrics
            item(key = "bento_metrics") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoStatTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Extension,
                        label = "Modul Aktif",
                        value = if (state.isConnected) state.moduleCount.toString() else "—",
                        accent = ExpressiveMint,
                        containerColor = ExpressiveMintContainer.copy(alpha = 0.36f),
                        onClick = { navigator.navigate(ModuleScreenDestination) }
                    )
                    BentoStatTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Security,
                        label = "SuperUser",
                        value = if (state.isConnected) state.superuserCount.toString() else "—",
                        accent = ExpressiveSlate,
                        containerColor = ExpressiveSlateContainer.copy(alpha = 0.45f),
                        onClick = { navigator.navigate(SuperUserScreenDestination) }
                    )
                }
            }

            // Expressive Feature Hub Section
            item(key = "hub_header") {
                ExpressiveSectionHeader(
                    eyebrow = "FITUR UNGGULAN",
                    title = "AsepmelaliSU Hub"
                )
            }

            // Play Integrity Fixer Expressive Card
            item(key = "hub_integrity") {
                FeatureLaunchCard(
                    icon = Icons.Filled.VerifiedUser,
                    title = "Play Integrity Fixer",
                    subtitle = if (state.isRedmi8Olive)
                        "Profil Redmi 8 (olive) siap — audit anti-bocor root, update PIF JSON & guard bootloader."
                    else
                        "Audit keamanan, sembunyikan bootloader unlocked, update PIF & TrickyStore target.",
                    badgeText = if (state.isRedmi8Olive) "REDMI 8 OLIVE" else "ANTI-LEAK",
                    accent = ExpressiveMint,
                    badgeContainer = ExpressiveMintContainer,
                    onClick = { navigator.navigate(IntegrityFixerScreenDestination) }
                )
            }

            // Migration Center Expressive Card
            item(key = "hub_migration") {
                FeatureLaunchCard(
                    icon = Icons.Filled.SyncAlt,
                    title = "Migrasi dari KernelSU Asli",
                    subtitle = if (state.detectedOriginalKsuPkg != null)
                        "Terdeteksi ${state.detectedOriginalKsuPkg} · Sinkronisasi instan, backup ZIP & restore modul."
                    else
                        "Sinkronisasi modul di /data/adb/modules, backup arsip ZIP & batch restore Terminal Animasi.",
                    badgeText = if (state.isConnected) "${state.moduleCount} MODUL" else "SETUP",
                    accent = ExpressiveAmber,
                    badgeContainer = ExpressiveAmberContainer,
                    onClick = { navigator.navigate(MigrationScreenDestination) }
                )
            }

            // Module Store Expressive Card
            item(key = "hub_store") {
                FeatureLaunchCard(
                    icon = Icons.Filled.Storefront,
                    title = "Live Module Store",
                    subtitle = "Cari & pasang modul langsung dari MMRL, Alt-Repo, dan GitHub Releases dengan Terminal Animasi.",
                    badgeText = "LIVE REPO",
                    accent = ExpressiveSlate,
                    badgeContainer = ExpressiveSlateContainer,
                    onClick = { navigator.navigate(ModuleStoreScreenDestination) }
                )
            }

            // Device & Kernel Spec Card
            item(key = "info_header") {
                ExpressiveSectionHeader(
                    eyebrow = "SISTEM & KERNEL",
                    title = "Informasi Perangkat"
                )
            }

            item(key = "info_card") {
                ExpressiveInfoCard(state = state)
            }
        }
    }
}

@Composable
fun RebootDropdownItem(@StringRes id: Int, reason: String = "") {
    val scope = rememberCoroutineScope()
    DropdownMenuItem(
        text = { Text(stringResource(id)) },
        onClick = {
            scope.launch(Dispatchers.IO) {
                reboot(reason)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    kernelVersion: KernelVersion,
    isConnected: Boolean,
    onRefreshClick: () -> Unit,
    onInstallClick: () -> Unit,
    onSettingsClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.asepmelali_logo),
                    contentDescription = "AsepmelaliSU",
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Expressive Dark Edition",
                        style = MaterialTheme.typography.labelSmall,
                        color = ExpressiveMint
                    )
                }
            }
        },
        actions = {
            if (kernelVersion.isGKI()) {
                IconButton(onClick = onInstallClick) {
                    Icon(Icons.Filled.Archive, contentDescription = stringResource(id = R.string.install))
                }
            }

            IconButton(onClick = onRefreshClick) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(id = R.string.refresh))
            }

            if (isConnected) {
                var showDropdown by remember { mutableStateOf(false) }
                IconButton(onClick = { showDropdown = true }) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = stringResource(id = R.string.reboot))
                    DropdownMenu(
                        expanded = showDropdown,
                        onDismissRequest = { showDropdown = false }
                    ) {
                        RebootDropdownItem(id = R.string.reboot)
                        val pm = LocalContext.current.getSystemService(Context.POWER_SERVICE) as PowerManager?
                        @Suppress("DEPRECATION")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && pm?.isRebootingUserspaceSupported == true) {
                            RebootDropdownItem(id = R.string.reboot_userspace, reason = "userspace")
                        }
                        RebootDropdownItem(id = R.string.reboot_recovery, reason = "recovery")
                        RebootDropdownItem(id = R.string.reboot_bootloader, reason = "bootloader")
                        RebootDropdownItem(id = R.string.reboot_download, reason = "download")
                        RebootDropdownItem(id = R.string.reboot_edl, reason = "edl")
                    }
                }
            }

            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(id = R.string.settings))
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Composable
private fun ExpressiveStatusHeroCard(
    state: KernelSnapshot,
    onOpenOriginalKsu: () -> Unit,
    onRetryBridge: () -> Unit,
    onInstallClick: () -> Unit
) {
    val connected = state.isConnected
    val accent = when {
        state.isLoading -> ExpressiveSlate
        connected -> StatusEmerald
        else -> ExpressiveAmber
    }
    val container = when {
        state.isLoading -> MaterialTheme.colorScheme.surfaceContainer
        connected -> ExpressiveMintContainer.copy(alpha = 0.50f)
        else -> ExpressiveAmberContainer.copy(alpha = 0.35f)
    }

    ExpressiveCard(
        containerColor = container,
        borderColor = accent.copy(alpha = 0.42f),
        shape = RoundedCornerShape(28.dp),
        onClick = if (connected && state.kernelVersion.isGKI()) onInstallClick else null
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val modeBadge = when {
                    state.isLoading -> "MEMERIKSA..."
                    state.isNativeManager && state.isLkmMode == true -> "AKTIF · LKM"
                    state.isNativeManager && state.kernelVersion.isGKI() -> "AKTIF · GKI"
                    state.isNativeManager -> "AKTIF · NON-GKI"
                    state.hasRootBridge -> "AKTIF · ROOT BRIDGE"
                    else -> "BUTUH IZIN ROOT"
                }
                ExpressivePillBadge(
                    text = modeBadge,
                    containerColor = accent.copy(alpha = 0.18f),
                    contentColor = accent,
                    pulsingDot = connected || state.isLoading
                )
                if (state.isRedmi8Olive) {
                    ExpressivePillBadge(
                        text = "REDMI 8 OLIVE",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = ExpressiveMint
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = if (connected) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(34.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            state.isLoading -> "Menghubungkan ke KernelSU..."
                            connected -> buildString {
                                append("AsepmelaliSU Berfungsi")
                                if (state.isSafeMode) append(" [Safe Mode]")
                            }
                            else -> "Hubungkan Bridge KernelSU"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            state.isLoading -> "Memeriksa prctl, RootService & /data/adb/ksud..."
                            connected -> {
                                val verText = state.ksuVersion?.let { "KernelSU v$it" } ?: "KernelSU 4.9 / Non-GKI"
                                val modeText = if (state.isNativeManager) "Native Manager" else "Side-by-Side Root Bridge"
                                "$verText · $modeText"
                            }
                            else -> "Buka KernelSU asli -> tab SuperUser -> aktifkan izin Root untuk AsepmelaliSU agar semua modul & fitur aktif 100%."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!state.isLoading && !connected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenOriginalKsu,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka KernelSU Asli")
                    }
                    OutlinedButton(
                        onClick = onRetryBridge,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Cek Ulang")
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoStatTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    containerColor: Color,
    onClick: () -> Unit
) {
    ExpressiveCard(
        modifier = modifier,
        containerColor = containerColor,
        borderColor = accent.copy(alpha = 0.30f),
        shape = RoundedCornerShape(24.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}

@Composable
private fun FeatureLaunchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    accent: Color,
    badgeContainer: Color,
    onClick: () -> Unit
) {
    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = accent.copy(alpha = 0.28f),
        shape = RoundedCornerShape(24.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ExpressivePillBadge(
                        text = badgeText,
                        containerColor = badgeContainer,
                        contentColor = accent
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun WarningCard(
    message: String,
    color: Color = ExpressiveCoralContainer,
    onClick: (() -> Unit)? = null
) {
    ExpressiveCard(
        containerColor = color,
        borderColor = ExpressiveCoral.copy(alpha = 0.4f),
        shape = RoundedCornerShape(22.dp),
        onClick = onClick
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun ExpressiveInfoCard(state: KernelSnapshot) {
    val context = LocalContext.current
    val managerVersion = remember(context) { getManagerVersion(context) }
    val selinuxLabel = getSELinuxStatus()

    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoRow("Perangkat", "${state.deviceModel} (${state.deviceCodename}) · Android ${Build.VERSION.RELEASE}")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            InfoRow(stringResource(R.string.home_kernel), state.kernelRelease.ifBlank { state.kernelVersion.toString() }, mono = true)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            InfoRow(stringResource(R.string.home_manager_version), "${managerVersion.first} (${managerVersion.second})")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_selinux_status),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val enforcing = state.seLinuxRaw.equals("Enforcing", true)
                ExpressivePillBadge(
                    text = selinuxLabel,
                    containerColor = if (enforcing) ExpressiveMintContainer else ExpressiveAmberContainer,
                    contentColor = if (enforcing) StatusEmerald else ExpressiveAmber
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            InfoRow(stringResource(R.string.home_fingerprint), Build.FINGERPRINT, mono = true)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, mono: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

fun getManagerVersion(context: Context): Pair<String, Long> {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)!!
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    return Pair(packageInfo.versionName ?: "v1.0.5", versionCode)
}
