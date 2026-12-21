package me.weishu.kernelsu.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.AppProfileScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.ExpressiveCard
import me.weishu.kernelsu.ui.component.ExpressivePillBadge
import me.weishu.kernelsu.ui.component.SearchAppBar
import me.weishu.kernelsu.ui.migration.MigrationEngine
import me.weishu.kernelsu.ui.theme.ExpressiveAmber
import me.weishu.kernelsu.ui.theme.ExpressiveAmberContainer
import me.weishu.kernelsu.ui.theme.ExpressiveMint
import me.weishu.kernelsu.ui.theme.ExpressiveMintContainer
import me.weishu.kernelsu.ui.theme.ExpressiveSlate
import me.weishu.kernelsu.ui.theme.ExpressiveSlateContainer
import me.weishu.kernelsu.ui.theme.StatusEmerald
import me.weishu.kernelsu.ui.util.AsepKernelState
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun SuperUserScreen(navigator: DestinationsNavigator) {
    val viewModel = viewModel<SuperUserViewModel>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    val kernelState by AsepKernelState.state.collectAsState()

    LaunchedEffect(key1 = kernelState.isConnected) {
        if (kernelState.isConnected && viewModel.appList.isEmpty()) {
            viewModel.fetchAppList()
        }
    }

    LaunchedEffect(viewModel.search) {
        if (viewModel.search.isEmpty()) {
            listState.scrollToItem(0)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SearchAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.superuser), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (kernelState.isConnected) "${kernelState.superuserCount} aplikasi diizinkan" else "Menunggu Root Bridge",
                            style = MaterialTheme.typography.labelSmall,
                            color = ExpressiveMint
                        )
                    }
                },
                searchText = viewModel.search,
                onSearchTextChange = { viewModel.search = it },
                onClearClick = { viewModel.search = "" },
                dropdownContent = {
                    var showDropdown by remember { mutableStateOf(false) }

                    IconButton(onClick = { showDropdown = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(id = R.string.settings)
                        )

                        DropdownMenu(expanded = showDropdown, onDismissRequest = {
                            showDropdown = false
                        }) {
                            DropdownMenuItem(text = {
                                Text(stringResource(R.string.refresh))
                            }, onClick = {
                                scope.launch { viewModel.fetchAppList() }
                                showDropdown = false
                            })
                            DropdownMenuItem(text = {
                                Text(
                                    if (viewModel.showSystemApps) {
                                        stringResource(R.string.hide_system_apps)
                                    } else {
                                        stringResource(R.string.show_system_apps)
                                    }
                                )
                            }, onClick = {
                                viewModel.showSystemApps = !viewModel.showSystemApps
                                showDropdown = false
                            })
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        if (!kernelState.isConnected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveCard(shape = RoundedCornerShape(28.dp)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ExpressiveAmber, modifier = Modifier.size(40.dp))
                        Text("Root Bridge Belum Aktif", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Izinkan akses Root untuk AsepmelaliSU di aplikasi KernelSU asli terlebih dahulu untuk melihat & mengelola aplikasi SuperUser.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { MigrationEngine.launchOriginalKsu(context, kernelState.detectedOriginalKsuPkg) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka KernelSU Asli")
                        }
                    }
                }
            }
            return@Scaffold
        }

        PullToRefreshBox(
            modifier = Modifier.padding(innerPadding),
            onRefresh = {
                scope.launch { viewModel.fetchAppList() }
            },
            isRefreshing = viewModel.isRefreshing
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Bridge mode info card when running side-by-side with original KernelSU
                if (!kernelState.isNativeManager) {
                    item(key = "bridge_notice") {
                        ExpressiveCard(
                            containerColor = ExpressiveSlateContainer.copy(alpha = 0.45f),
                            borderColor = ExpressiveSlate.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mode Side-by-Side Root Bridge", style = MaterialTheme.typography.titleSmall, color = ExpressiveSlate)
                                    Text(
                                        "Daftar izin Root & Umount terbaca live dari kernel. Untuk mengubah toggle allowlist kernel, buka KernelSU Asli.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { MigrationEngine.launchOriginalKsu(context, kernelState.detectedOriginalKsuPkg) },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Buka KSU", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                items(
                    items = viewModel.appList,
                    key = { it.packageName + ":" + it.uid }
                ) { app ->
                    AppItem(app) {
                        navigator.navigate(AppProfileScreenDestination(app))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppItem(
    app: SuperUserViewModel.AppInfo,
    onClickListener: () -> Unit,
) {
    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = if (app.allowSu) ExpressiveMint.copy(alpha = 0.32f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(22.dp),
        onClick = onClickListener
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(app.packageInfo)
                    .crossfade(true)
                    .build(),
                contentDescription = app.label,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.allowSu || app.shouldUmount || app.hasCustomProfile) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (app.allowSu) {
                            ExpressivePillBadge(
                                text = "ROOT",
                                containerColor = ExpressiveMintContainer,
                                contentColor = StatusEmerald
                            )
                        } else if (app.shouldUmount) {
                            ExpressivePillBadge(
                                text = "UMOUNT",
                                containerColor = ExpressiveSlateContainer,
                                contentColor = ExpressiveSlate
                            )
                        }
                        if (app.hasCustomProfile) {
                            ExpressivePillBadge(
                                text = "CUSTOM",
                                containerColor = ExpressiveAmberContainer,
                                contentColor = ExpressiveAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LabelText(label: String) {
    Box(modifier = Modifier.padding(top = 4.dp, end = 6.dp)) {
        ExpressivePillBadge(
            text = label,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = ExpressiveMint
        )
    }
}

