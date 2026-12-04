package ua.rienquunreve.posylka.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.notify.ParcelNotifier
import ua.rienquunreve.posylka.sync.ParcelSyncWorker
import ua.rienquunreve.posylka.ui.clipboard.ClipboardTrackHelper
import ua.rienquunreve.posylka.ui.screens.AddParcelDialog
import ua.rienquunreve.posylka.ui.screens.ParcelDetailScreen
import ua.rienquunreve.posylka.ui.screens.ParcelsListScreen
import ua.rienquunreve.posylka.ui.screens.SettingsScreen
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

object PosylkaRoutes {
    const val PARCELS = "parcels"
    const val SETTINGS = "settings"
    const val DETAIL_ARG_ID = "parcelId"
    const val DETAIL_PATTERN = "detail/{$DETAIL_ARG_ID}"

    fun detail(parcelId: Long): String = "detail/$parcelId"
}

private enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    PARCELS(
        route = PosylkaRoutes.PARCELS,
        labelRes = R.string.posylka_nav_parcels,
        icon = Icons.Rounded.Inventory2,
    ),
    SETTINGS(
        route = PosylkaRoutes.SETTINGS,
        labelRes = R.string.posylka_nav_settings,
        icon = Icons.Rounded.Settings,
    ),
}

@Composable
fun PosylkaAppRoot(
    viewModel: PosylkaViewModel,
    initialParcelId: Long? = null,
    onInitialParcelConsumed: () -> Unit = {},
) {
    val colors = PosylkaTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var addDialogPrefill by rememberSaveable { mutableStateOf("") }
    var resumeTick by remember { mutableIntStateOf(0) }
    var didInitialWidgetSkip by remember { mutableStateOf(false) }

    // Observe foreground resume events to trigger privacy-safe clipboard inspection.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Check clipboard only when the window is actively focused in the foreground.
    LaunchedEffect(isWindowFocused, resumeTick) {
        if (isWindowFocused) {
            val candidate = ClipboardTrackHelper.readTrackingCandidate(
                context = context,
                ignoreLastAppCopied = true,
            )
            viewModel.updateClipboardSuggestion(candidate?.trackingNumber)
        }
    }

    // Surface transient network/action errors in a warm snackbar.
    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(error)
        viewModel.clearError()
    }

    // Keep Glance home-screen widgets synchronized with parcel and theme changes.
    val widgetSyncKey = remember(
        uiState.parcels,
        uiState.settings.themeMode,
        uiState.settings.dynamicColors,
    ) {
        Triple(
            uiState.activeParcels.map {
                Triple(it.id, it.stage, it.statusText) to (it.title to it.lastUpdatedMs)
            },
            uiState.settings.themeMode,
            uiState.settings.dynamicColors,
        )
    }
    LaunchedEffect(widgetSyncKey) {
        if (!didInitialWidgetSkip) {
            didInitialWidgetSkip = true
            return@LaunchedEffect
        }
        delay(400L)
        ParcelSyncWorker.requestWidgetUpdate(context)
    }

    // Deep-link directly to parcel details when launched from a status notification.
    LaunchedEffect(initialParcelId) {
        val targetId = initialParcelId ?: return@LaunchedEffect
        onInitialParcelConsumed()
        if (targetId > 0L) {
            navController.navigate(PosylkaRoutes.detail(targetId)) {
                launchSingleTop = true
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.route == null ||
        TopLevelDestination.entries.any { dest ->
            currentDestination.hierarchy.any { it.route == dest.route }
        }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (showBottomBar) Modifier else Modifier.navigationBarsPadding(),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = MaterialTheme.shapes.small,
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                    actionColor = MaterialTheme.colorScheme.primaryContainer,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = colors.hairline)
                    NavigationBar(
                        containerColor = colors.cardBg,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 0.dp,
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(destination.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = stringResource(destination.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = colors.mutedInk,
                                    unselectedTextColor = colors.mutedInk,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = PosylkaRoutes.PARCELS,
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
                .consumeWindowInsets(outerPadding),
        ) {
            composable(route = PosylkaRoutes.PARCELS) {
                ParcelsTabScreen(
                    uiState = uiState,
                    onRefreshAll = viewModel::refreshAll,
                    onLoadDemo = viewModel::loadDemoParcels,
                    onClearDemo = viewModel::clearDemoParcels,
                    onParcelClick = { parcelId ->
                        navController.navigate(PosylkaRoutes.detail(parcelId)) {
                            launchSingleTop = true
                        }
                    },
                    onAddClick = { prefillTrack ->
                        addDialogPrefill = prefillTrack.orEmpty()
                        showAddDialog = true
                    },
                    onArchiveToggle = { parcelId, _ ->
                        viewModel.toggleArchive(parcelId)
                    },
                    onDelete = viewModel::deleteParcel,
                )
            }

            composable(route = PosylkaRoutes.SETTINGS) {
                SettingsScreen(
                    settings = uiState.settings,
                    onBack = {
                        navController.navigate(PosylkaRoutes.PARCELS) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onThemeModeChange = viewModel::setThemeMode,
                    onDynamicColorsChange = viewModel::setDynamicColors,
                    onNotificationsEnabledChange = viewModel::setNotificationsEnabled,
                    onSyncIntervalChange = viewModel::setSyncInterval,
                    onSaveNovaPoshtaKey = viewModel::setNovaPoshtaKey,
                    onSaveUkrposhtaToken = viewModel::setUkrposhtaToken,
                    onSaveMeestToken = viewModel::setMeestToken,
                    onOpenUrl = { url ->
                        if (!openExternalUrl(context, url)) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.posylka_snackbar_open_url_error),
                                )
                            }
                        }
                    },
                )
            }

            composable(
                route = PosylkaRoutes.DETAIL_PATTERN,
                arguments = listOf(
                    navArgument(PosylkaRoutes.DETAIL_ARG_ID) {
                        type = NavType.LongType
                    },
                ),
            ) { backStackEntry ->
                val parcelId = backStackEntry.arguments?.getLong(PosylkaRoutes.DETAIL_ARG_ID) ?: -1L
                val cachedParcel = uiState.parcelById(parcelId)
                var hasEmitted by remember(parcelId) { mutableStateOf(cachedParcel != null) }
                var observedParcel by remember(parcelId) { mutableStateOf(cachedParcel) }

                LaunchedEffect(parcelId) {
                    if (parcelId > 0L) {
                        ParcelNotifier(context).cancel(parcelId)
                        viewModel.observeParcel(parcelId).collect { latest ->
                            observedParcel = latest
                            hasEmitted = true
                        }
                    } else {
                        hasEmitted = true
                    }
                }

                val currentParcel = observedParcel
                when {
                    currentParcel != null -> {
                        ParcelDetailScreen(
                            parcel = currentParcel,
                            isRefreshing = uiState.isParcelRefreshing(currentParcel.id),
                            onBack = { navController.popBackStack() },
                            onRefresh = { viewModel.refreshOne(currentParcel.id) },
                            onCopyTracking = {
                                val copied = ClipboardTrackHelper.copyTrackingNumber(
                                    context = context,
                                    trackingNumber = currentParcel.trackingNumber,
                                    label = currentParcel.displayTitle,
                                )
                                if (copied) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.action_copied),
                                        )
                                    }
                                }
                            },
                            onShareTracking = {
                                if (!shareParcel(context, currentParcel)) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.posylka_snackbar_open_url_error),
                                        )
                                    }
                                }
                            },
                            onOpenOfficialWeb = { url ->
                                if (!openExternalUrl(context, url)) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.posylka_snackbar_open_url_error),
                                        )
                                    }
                                }
                            },
                            onArchiveToggle = { viewModel.toggleArchive(currentParcel.id) },
                            onDelete = {
                                viewModel.deleteParcel(currentParcel.id)
                                navController.popBackStack()
                            },
                        )
                    }

                    !hasEmitted -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    else -> {
                        MissingParcelScreen(
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddParcelDialog(
            initialTracking = addDialogPrefill,
            onDismiss = {
                showAddDialog = false
                addDialogPrefill = ""
            },
            onSave = { trackingNumber, carrier, title, phone ->
                showAddDialog = false
                addDialogPrefill = ""
                viewModel.addParcel(
                    trackingNumber = trackingNumber,
                    title = title,
                    carrier = carrier,
                    phone = phone,
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParcelsTabScreen(
    uiState: PosylkaUiState,
    onRefreshAll: () -> Unit,
    onLoadDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onParcelClick: (Long) -> Unit,
    onAddClick: (prefillTrack: String?) -> Unit,
    onArchiveToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val colors = PosylkaTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val hasDemoParcels = remember(uiState.parcels) { uiState.parcels.any { it.isDemo } }
    val hasActiveParcels = uiState.activeParcels.isNotEmpty()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(32.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshAll,
                        enabled = !uiState.isRefreshing && hasActiveParcels,
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_refresh_all),
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.posylka_cd_more_options),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = colors.cardBg,
                        ) {
                            if (hasDemoParcels) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_clear_demo)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onClearDemo()
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_load_demo)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onLoadDemo()
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = colors.softSurface,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ParcelsListScreen(
                parcels = uiState.parcels,
                isRefreshing = uiState.isRefreshing,
                clipboardSuggestion = uiState.clipboardSuggestion?.let {
                    it.trackingNumber to it.carrier
                },
                onRefresh = onRefreshAll,
                onParcelClick = onParcelClick,
                onAddClick = onAddClick,
                onArchiveToggle = onArchiveToggle,
                onDelete = onDelete,
                onLoadDemo = onLoadDemo,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MissingParcelScreen(
    onBack: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.posylka_cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.posylka_detail_not_found),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mutedInk,
            )
        }
    }
}

private fun openExternalUrl(context: Context, url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun shareParcel(context: Context, parcel: Parcel): Boolean {
    val carrierName = context.getString(ParcelNotifier.carrierNameRes(parcel.carrier))
    val status = parcel.statusText.trim().ifBlank {
        context.getString(ParcelNotifier.stageLabelRes(parcel.stage))
    }
    val officialUrl = CarrierDetector.officialWebUrl(parcel.carrier, parcel.trackingNumber)
    val shareText = context.getString(
        R.string.posylka_share_parcel_text,
        parcel.displayTitle,
        carrierName,
        parcel.trackingNumber,
        status,
        officialUrl,
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, parcel.displayTitle)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    val chooser = Intent.createChooser(
        sendIntent,
        context.getString(R.string.posylka_share_chooser_title),
    ).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return runCatching {
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}
