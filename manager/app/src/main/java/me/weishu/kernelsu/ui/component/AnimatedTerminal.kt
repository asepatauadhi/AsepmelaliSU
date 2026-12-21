package me.weishu.kernelsu.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.theme.ExpressiveMint
import me.weishu.kernelsu.ui.theme.ExpressiveMintContainer
import me.weishu.kernelsu.ui.theme.StatusAmber
import me.weishu.kernelsu.ui.theme.StatusCoral
import me.weishu.kernelsu.ui.theme.StatusCyan
import me.weishu.kernelsu.ui.theme.StatusEmerald
import me.weishu.kernelsu.ui.theme.TerminalHeader
import me.weishu.kernelsu.ui.theme.TerminalSurface
import java.util.Locale

enum class TerminalRunState {
    RUNNING,
    SUCCESS,
    FAILED
}

enum class TerminalLineKind {
    BANNER,
    STEP,
    SUCCESS,
    WARNING,
    ERROR,
    NORMAL
}

@Immutable
data class TerminalLine(
    val id: Int,
    val text: String,
    val kind: TerminalLineKind
)

fun classifyTerminalLine(raw: String, isStderr: Boolean = false): TerminalLineKind {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase(Locale.ROOT)
    return when {
        isStderr && (lower.contains("error") || lower.contains("fail") || lower.contains("abort") || lower.contains("denied")) ->
            TerminalLineKind.ERROR
        trimmed.startsWith("===") || trimmed.startsWith("***") || trimmed.startsWith("---") || trimmed.startsWith(">>>") ->
            TerminalLineKind.BANNER
        lower.contains("error:") || lower.contains("failed") || lower.contains("gagal") || lower.contains("abort") || trimmed.startsWith("!") ->
            TerminalLineKind.ERROR
        lower.contains("warn") || lower.contains("skip") || lower.contains("catatan:") ->
            TerminalLineKind.WARNING
        lower.contains("done") || lower.contains("success") || lower.contains("selesai") ||
            lower.contains("berhasil") || trimmed.startsWith("✔") || trimmed.startsWith("✓") ->
            TerminalLineKind.SUCCESS
        trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("[") || trimmed.startsWith(">") ->
            TerminalLineKind.STEP
        else -> TerminalLineKind.NORMAL
    }
}

fun detectStageLabel(lines: List<TerminalLine>, state: TerminalRunState): String {
    if (state == TerminalRunState.SUCCESS) return "Pemasangan selesai!"
    if (state == TerminalRunState.FAILED) return "Proses terhenti dengan error"
    val recent = lines.takeLast(4).joinToString(" ") { it.text.lowercase(Locale.ROOT) }
    return when {
        recent.contains("unzip") || recent.contains("extract") || recent.contains("ekstrak") -> "Mengekstrak arsip modul..."
        recent.contains("customize") || recent.contains("install") || recent.contains("mount") -> "Menjalankan skrip instalasi..."
        recent.contains("perm") || recent.contains("chmod") || recent.contains("sepolicy") -> "Mengatur izin & SELinux..."
        recent.contains("download") || recent.contains("unduh") -> "Mengunduh berkas..."
        recent.contains("pif") || recent.contains("resetprop") || recent.contains("tricky") -> "Menerapkan proteksi Play Integrity..."
        lines.isEmpty() -> "Menginisialisasi root shell..."
        else -> "Memproses perintah..."
    }
}

@Composable
fun AnimatedTerminalConsole(
    title: String,
    commandLabel: String,
    lines: List<TerminalLine>,
    runState: TerminalRunState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(runState) {
        if (runState == TerminalRunState.RUNNING) {
            val start = System.currentTimeMillis() - elapsedMs
            while (true) {
                elapsedMs = System.currentTimeMillis() - start
                delay(100L)
            }
        }
    }

    val isAtBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            layout.totalItemsCount == 0 || lastVisible >= layout.totalItemsCount - 3
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty() && isAtBottom) {
            listState.animateScrollToItem(lines.size)
        }
    }

    val stageLabel = remember(lines.size, runState) {
        detectStageLabel(lines, runState)
    }

    val accentColor = when (runState) {
        TerminalRunState.RUNNING -> ExpressiveMint
        TerminalRunState.SUCCESS -> StatusEmerald
        TerminalRunState.FAILED -> StatusCoral
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Expressive animated status banner
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedStatusEmblem(runState = runState, accent = accentColor)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        AnimatedContent(
                            targetState = stageLabel,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically { it / 2 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically { -it / 2 })
                            },
                            label = "stageText"
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Elapsed timer & line badge
                    Column(horizontalAlignment = Alignment.End) {
                        val secs = elapsedMs / 1000.0
                        Text(
                            text = String.format(Locale.US, "%05.1fs", secs),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${lines.size} baris",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Animated progress bar along bottom edge of header card
                when (runState) {
                    TerminalRunState.RUNNING -> {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = ExpressiveMint,
                            trackColor = ExpressiveMintContainer.copy(alpha = 0.45f)
                        )
                    }
                    TerminalRunState.SUCCESS -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(StatusEmerald)
                        )
                    }
                    TerminalRunState.FAILED -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(StatusCoral)
                        )
                    }
                }
            }
        }

        // Animated Dark Terminal Viewport
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = TerminalSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Terminal window bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TerminalHeader)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Expressive status dots
                        Box(Modifier.size(9.dp).clip(CircleShape).background(StatusCoral.copy(alpha = 0.85f)))
                        Box(Modifier.size(9.dp).clip(CircleShape).background(StatusAmber.copy(alpha = 0.85f)))
                        Box(Modifier.size(9.dp).clip(CircleShape).background(StatusEmerald.copy(alpha = 0.85f)))
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = ExpressiveMint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = commandLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Virtualized animated log stream
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 12.dp,
                            bottom = 84.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        items(
                            items = lines,
                            key = { it.id },
                            contentType = { it.kind }
                        ) { line ->
                            AnimatedTerminalLineRow(line = line)
                        }

                        // Active blinking prompt line
                        item(key = "active_cursor") {
                            TerminalCursorFooter(runState = runState)
                        }
                    }
                }

                // Subtle bottom gradient vignette for sleek scrolling polish
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, TerminalSurface)
                            )
                        )
                )

                // Floating scroll-to-bottom button when user scrolls up
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isAtBottom && lines.size > 10,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                listState.animateScrollToItem(lines.size)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll ke bawah")
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedStatusEmblem(runState: TerminalRunState, accent: Color) {
    val infinite = rememberInfiniteTransition(label = "orbPulse")
    val ringScale by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringScale"
    )
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringAlpha"
    )

    Box(
        modifier = Modifier.size(44.dp),
        contentAlignment = Alignment.Center
    ) {
        if (runState == TerminalRunState.RUNNING) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = ringScale
                        scaleY = ringScale
                        alpha = ringAlpha
                    }
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        AnimatedContent(
            targetState = runState,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith
                    (scaleOut() + fadeOut())
            },
            label = "emblemState"
        ) { state ->
            when (state) {
                TerminalRunState.RUNNING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = accent,
                        strokeWidth = 3.dp
                    )
                }
                TerminalRunState.SUCCESS -> {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = StatusEmerald,
                        modifier = Modifier.size(34.dp)
                    )
                }
                TerminalRunState.FAILED -> {
                    Icon(
                        imageVector = Icons.Filled.Error,
                        contentDescription = null,
                        tint = StatusCoral,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedTerminalLineRow(line: TerminalLine) {
    val animProgress = remember(line.id) { Animatable(0f) }
    LaunchedEffect(line.id) {
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
        )
    }

    val textColor = when (line.kind) {
        TerminalLineKind.BANNER -> ExpressiveMint
        TerminalLineKind.STEP -> StatusCyan
        TerminalLineKind.SUCCESS -> StatusEmerald
        TerminalLineKind.WARNING -> StatusAmber
        TerminalLineKind.ERROR -> StatusCoral
        TerminalLineKind.NORMAL -> Color(0xFFE2E8F0)
    }

    val weight = if (line.kind == TerminalLineKind.BANNER || line.kind == TerminalLineKind.ERROR) {
        FontWeight.SemiBold
    } else {
        FontWeight.Normal
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animProgress.value
                translationY = (1f - animProgress.value) * 14f
            },
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = String.format(Locale.US, "%03d ", (line.id + 1).coerceAtMost(999)),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = Color(0xFF475569)
        )
        Text(
            text = line.text,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontWeight = weight,
            color = textColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TerminalCursorFooter(runState: TerminalRunState) {
    val infinite = rememberInfiniteTransition(label = "cursorBlink")
    val cursorAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    Row(
        modifier = Modifier.padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when (runState) {
                TerminalRunState.RUNNING -> "root@asepmelali:~# "
                TerminalRunState.SUCCESS -> "root@asepmelali:~# exit 0 "
                TerminalRunState.FAILED -> "root@asepmelali:~# exit !0 "
            },
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = when (runState) {
                TerminalRunState.RUNNING -> ExpressiveMint
                TerminalRunState.SUCCESS -> StatusEmerald
                TerminalRunState.FAILED -> StatusCoral
            }
        )
        if (runState == TerminalRunState.RUNNING) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(14.dp)
                    .graphicsLayer { alpha = cursorAlpha }
                    .background(ExpressiveMint, RoundedCornerShape(2.dp))
            )
        }
    }
}
