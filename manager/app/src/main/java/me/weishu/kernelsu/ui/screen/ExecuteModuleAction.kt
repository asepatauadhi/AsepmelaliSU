package me.weishu.kernelsu.ui.screen

import android.os.Environment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.lifecycle.compose.dropUnlessResumed
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.AnimatedTerminalConsole
import me.weishu.kernelsu.ui.component.KeyEventBlocker
import me.weishu.kernelsu.ui.component.TerminalLine
import me.weishu.kernelsu.ui.component.TerminalRunState
import me.weishu.kernelsu.ui.component.classifyTerminalLine
import me.weishu.kernelsu.ui.util.LocalSnackbarHost
import me.weishu.kernelsu.ui.util.runModuleAction
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
@Destination<RootGraph>
fun ExecuteModuleActionScreen(navigator: DestinationsNavigator, moduleId: String) {
    val lines = remember { mutableStateListOf<TerminalLine>() }
    val logContent = rememberSaveable { StringBuilder() }
    var started by rememberSaveable { mutableStateOf(false) }
    var runState by rememberSaveable { mutableStateOf(TerminalRunState.RUNNING) }

    val snackBarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (started) return@LaunchedEffect
        started = true
        var nextId = 0

        fun pushLine(raw: String, isStderr: Boolean = false) {
            val cleaned = raw.replace("\u001B[H\u001B[J", "").trimEnd()
            if (cleaned.isEmpty()) return
            logContent.append(cleaned).append('\n')
            val line = TerminalLine(nextId++, cleaned, classifyTerminalLine(cleaned, isStderr))
            scope.launch(Dispatchers.Main) {
                lines.add(line)
            }
        }

        pushLine(">>> Menjalankan action.sh untuk modul: $moduleId")

        val ok = withContext(Dispatchers.IO) {
            runModuleAction(
                moduleId = moduleId,
                onStdout = { pushLine(it, false) },
                onStderr = { pushLine(it, true) }
            )
        }

        if (ok) {
            pushLine("✔ Aksi modul selesai!")
            runState = TerminalRunState.SUCCESS
        } else {
            pushLine("! Aksi modul berakhir dengan error.", true)
            runState = TerminalRunState.FAILED
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ActionTopBar(
                moduleId = moduleId,
                onBack = dropUnlessResumed { navigator.popBackStack() },
                onSave = {
                    scope.launch {
                        runCatching {
                            val format = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
                            val date = format.format(Date())
                            val file = File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                "AsepmelaliSU_action_${moduleId}_${date}.log"
                            )
                            withContext(Dispatchers.IO) { file.writeText(logContent.toString()) }
                            snackBarHost.showSnackbar("Log tersimpan di ${file.absolutePath}")
                        }.onFailure {
                            snackBarHost.showSnackbar("Gagal menyimpan log: ${it.message}")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackBarHost) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        KeyEventBlocker {
            it.key == Key.VolumeDown || it.key == Key.VolumeUp
        }
        AnimatedTerminalConsole(
            title = "Aksi: $moduleId",
            commandLabel = "ksud module action $moduleId",
            lines = lines,
            runState = runState,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionTopBar(moduleId: String, onBack: () -> Unit, onSave: () -> Unit) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        ),
        title = { Text("${stringResource(R.string.action)} · $moduleId") },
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
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
}
