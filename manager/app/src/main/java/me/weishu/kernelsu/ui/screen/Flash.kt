package me.weishu.kernelsu.ui.screen

import android.net.Uri
import android.os.Environment
import android.os.Parcelable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.AnimatedTerminalConsole
import me.weishu.kernelsu.ui.component.KeyEventBlocker
import me.weishu.kernelsu.ui.component.TerminalLine
import me.weishu.kernelsu.ui.component.TerminalLineKind
import me.weishu.kernelsu.ui.component.TerminalRunState
import me.weishu.kernelsu.ui.component.classifyTerminalLine
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.util.FlashResult
import me.weishu.kernelsu.ui.util.LkmSelection
import me.weishu.kernelsu.ui.util.LocalSnackbarHost
import me.weishu.kernelsu.ui.util.execRootScriptWithIO
import me.weishu.kernelsu.ui.util.flashModule
import me.weishu.kernelsu.ui.util.flashModuleFile
import me.weishu.kernelsu.ui.util.installBoot
import me.weishu.kernelsu.ui.util.reboot
import me.weishu.kernelsu.ui.util.restoreBoot
import me.weishu.kernelsu.ui.util.uninstallPermanently
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FlashingStatus {
    FLASHING,
    SUCCESS,
    FAILED
}

fun flashModulesSequentially(
    uris: List<Uri>,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    uris.forEachIndexed { idx, uri ->
        onStdout("=========================================")
        onStdout(">>> [${idx + 1}/${uris.size}] Memasang modul dari URI...")
        flashModule(uri, onStdout, onStderr).apply {
            if (code != 0) {
                return FlashResult(code, err, showReboot)
            }
        }
    }
    return FlashResult(0, "", true)
}

fun flashModuleFilesSequentially(
    paths: List<String>,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    paths.forEachIndexed { idx, path ->
        val f = File(path)
        onStdout("=========================================")
        onStdout(">>> [${idx + 1}/${paths.size}] Memasang: ${f.name}")
        flashModuleFile(f, onStdout, onStderr).apply {
            if (code != 0) {
                return FlashResult(code, err, showReboot)
            }
        }
    }
    return FlashResult(0, "", true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Destination<RootGraph>
fun FlashScreen(navigator: DestinationsNavigator, flashIt: FlashIt) {
    val lines = remember { mutableStateListOf<TerminalLine>() }
    val logContent = rememberSaveable { StringBuilder() }
    var showFloatAction by rememberSaveable { mutableStateOf(false) }
    var started by rememberSaveable { mutableStateOf(false) }
    var flashing by rememberSaveable { mutableStateOf(FlashingStatus.FLASHING) }

    val snackBarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    val headerTitle = remember(flashIt) {
        when (flashIt) {
            is FlashIt.FlashModules -> "Pemasangan Modul (${flashIt.uris.size})"
            is FlashIt.FlashModuleFiles -> flashIt.title.ifBlank { "Pemasangan Modul (${flashIt.paths.size})" }
            is FlashIt.RunShellScript -> flashIt.title.ifBlank { "AsepmelaliSU Terminal" }
            is FlashIt.FlashBoot -> "Patch Boot Image"
            FlashIt.FlashRestore -> "Pulihkan Boot Image"
            FlashIt.FlashUninstall -> "Hapus Permanen KernelSU"
        }
    }

    val commandBanner = remember(flashIt) {
        when (flashIt) {
            is FlashIt.FlashModules -> "ksud module install <zip>"
            is FlashIt.FlashModuleFiles -> "ksud module install ${File(flashIt.paths.firstOrNull() ?: "module.zip").name}"
            is FlashIt.RunShellScript -> "su -mm -c asepmelali_task.sh"
            is FlashIt.FlashBoot -> "ksud boot-patch"
            FlashIt.FlashRestore -> "ksud boot-restore"
            FlashIt.FlashUninstall -> "ksud uninstall"
        }
    }

    LaunchedEffect(Unit) {
        if (started) return@LaunchedEffect
        started = true
        var nextId = 0

        fun pushLine(raw: String, isStderr: Boolean = false) {
            val cleaned = raw.replace("\u001B[H\u001B[J", "").trimEnd()
            if (cleaned.isEmpty()) return
            logContent.append(cleaned).append('\n')
            val lineObj = TerminalLine(
                id = nextId++,
                text = cleaned,
                kind = classifyTerminalLine(cleaned, isStderr)
            )
            scope.launch(Dispatchers.Main) {
                lines.add(lineObj)
            }
        }

        pushLine(">>> AsepmelaliSU Animated Terminal v1.0.5")

        val result = withContext(Dispatchers.IO) {
            flashIt(
                flashIt = flashIt,
                onStdout = { pushLine(it, isStderr = false) },
                onStderr = { pushLine(it, isStderr = true) }
            )
        }

        if (result.code != 0) {
            pushLine("! Proses gagal (kode keluar: ${result.code})", isStderr = true)
            if (result.err.isNotBlank()) {
                result.err.lines().forEach { pushLine(it, isStderr = true) }
            }
            pushLine("Simpan log menggunakan ikon simpan di pojok kanan atas.", isStderr = false)
        } else {
            pushLine("=========================================")
            pushLine("✔ Semua proses selesai dengan sukses!")
            AsepKernelState.refreshAsync()
        }

        if (result.showReboot) {
            showFloatAction = true
        }
        flashing = if (result.code == 0) FlashingStatus.SUCCESS else FlashingStatus.FAILED
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopBar(
                flashing,
                onBack = dropUnlessResumed { navigator.popBackStack() },
                onSave = {
                    scope.launch {
                        runCatching {
                            val format = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
                            val date = format.format(Date())
                            val file = File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                "AsepmelaliSU_log_${date}.log"
                            )
                            withContext(Dispatchers.IO) {
                                file.writeText(logContent.toString())
                            }
                            snackBarHost.showSnackbar("Log tersimpan di ${file.absolutePath}")
                        }.onFailure {
                            snackBarHost.showSnackbar("Gagal menyimpan log: ${it.message}")
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showFloatAction,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) + fadeIn() + scaleIn(initialScale = 0.85f)
            ) {
                val rebootLabel = stringResource(id = R.string.reboot)
                ExtendedFloatingActionButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { reboot() }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Filled.Refresh, rebootLabel) },
                    text = { Text(text = "$rebootLabel Sekarang") },
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackBarHost) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        KeyEventBlocker {
            it.key == Key.VolumeDown || it.key == Key.VolumeUp
        }
        AnimatedTerminalConsole(
            title = headerTitle,
            commandLabel = commandBanner,
            lines = lines,
            runState = when (flashing) {
                FlashingStatus.FLASHING -> TerminalRunState.RUNNING
                FlashingStatus.SUCCESS -> TerminalRunState.SUCCESS
                FlashingStatus.FAILED -> TerminalRunState.FAILED
            },
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Parcelize
sealed class FlashIt : Parcelable {
    data class FlashBoot(val boot: Uri? = null, val lkm: LkmSelection, val ota: Boolean) : FlashIt()
    data class FlashModules(val uris: List<Uri>) : FlashIt()
    data class FlashModuleFiles(val paths: List<String>, val title: String = "") : FlashIt()
    data class RunShellScript(
        val title: String,
        val script: String,
        val showRebootOnSuccess: Boolean = false
    ) : FlashIt()
    data object FlashRestore : FlashIt()
    data object FlashUninstall : FlashIt()
}

fun flashIt(
    flashIt: FlashIt,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    return when (flashIt) {
        is FlashIt.FlashBoot -> installBoot(
            flashIt.boot,
            flashIt.lkm,
            flashIt.ota,
            onStdout,
            onStderr
        )
        is FlashIt.FlashModules -> flashModulesSequentially(flashIt.uris, onStdout, onStderr)
        is FlashIt.FlashModuleFiles -> flashModuleFilesSequentially(flashIt.paths, onStdout, onStderr)
        is FlashIt.RunShellScript -> execRootScriptWithIO(
            script = flashIt.script,
            onStdout = onStdout,
            onStderr = onStderr,
            showRebootOnSuccess = flashIt.showRebootOnSuccess
        )
        FlashIt.FlashRestore -> restoreBoot(onStdout, onStderr)
        FlashIt.FlashUninstall -> uninstallPermanently(onStdout, onStderr)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    status: FlashingStatus,
    onBack: () -> Unit = {},
    onSave: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        title = {
            Text(
                stringResource(
                    when (status) {
                        FlashingStatus.FLASHING -> R.string.flashing
                        FlashingStatus.SUCCESS -> R.string.flash_success
                        FlashingStatus.FAILED -> R.string.flash_failed
                    }
                )
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
        },
        actions = {
            IconButton(onClick = onSave) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = stringResource(id = R.string.save_log)
                )
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Preview
@Composable
fun InstallPreview() {
    InstallScreen(EmptyDestinationsNavigator)
}
