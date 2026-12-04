package ua.rienquunreve.posylka.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

private const val ERROR_TOKEN_REQUIRED = "TOKEN_REQUIRED"
private const val ERROR_UNKNOWN_CARRIER = "UNKNOWN_CARRIER"

private enum class ParcelTab(@StringRes val labelRes: Int) {
    ACTIVE(R.string.posylka_tab_active),
    DELIVERED(R.string.posylka_tab_delivered),
    ARCHIVED(R.string.posylka_tab_archived),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParcelsListScreen(
    parcels: List<Parcel>,
    isRefreshing: Boolean,
    clipboardSuggestion: Pair<String, Carrier>?,
    onRefresh: () -> Unit,
    onParcelClick: (Long) -> Unit,
    onAddClick: (prefillTrack: String?) -> Unit,
    onArchiveToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onLoadDemo: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(ParcelTab.ACTIVE) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dismissedClipboardTrack by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteParcel by remember { mutableStateOf<Parcel?>(null) }

    val activeCount = remember(parcels) {
        parcels.count { !it.archived && it.stage != DeliveryStage.DELIVERED }
    }
    val deliveredCount = remember(parcels) {
        parcels.count { !it.archived && it.stage == DeliveryStage.DELIVERED }
    }
    val archivedCount = remember(parcels) {
        parcels.count { it.archived }
    }

    val filteredParcels = remember(parcels, selectedTab, searchQuery) {
        val tabItems = when (selectedTab) {
            ParcelTab.ACTIVE -> parcels.filter { !it.archived && it.stage != DeliveryStage.DELIVERED }
            ParcelTab.DELIVERED -> parcels.filter { !it.archived && it.stage == DeliveryStage.DELIVERED }
            ParcelTab.ARCHIVED -> parcels.filter { it.archived }
        }
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            tabItems
        } else {
            val normalizedQuery = CarrierDetector.normalize(query)
            tabItems.filter { parcel ->
                parcel.title.contains(query, ignoreCase = true) ||
                    parcel.trackingNumber.contains(query, ignoreCase = true) ||
                    (normalizedQuery.isNotEmpty() && parcel.trackingNumber.contains(normalizedQuery, ignoreCase = true)) ||
                    parcel.statusText.contains(query, ignoreCase = true) ||
                    parcel.cityFrom.contains(query, ignoreCase = true) ||
                    parcel.cityTo.contains(query, ignoreCase = true) ||
                    parcel.branchTo.contains(query, ignoreCase = true)
            }
        }
    }

    val visibleClipboard = clipboardSuggestion?.takeIf { (track, _) ->
        track.isNotBlank() && track != dismissedClipboardTrack
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchAndQuickAddRow(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onAddClick = { onAddClick(null) },
            )

            FilterTabsBar(
                selectedTab = selectedTab,
                activeCount = activeCount,
                deliveredCount = deliveredCount,
                archivedCount = archivedCount,
                onTabSelected = { selectedTab = it },
            )

            AnimatedVisibility(
                visible = visibleClipboard != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                visibleClipboard?.let { (track, carrier) ->
                    ClipboardSuggestionBanner(
                        trackingNumber = track,
                        carrier = carrier,
                        onAdd = { onAddClick(track) },
                        onDismiss = { dismissedClipboardTrack = track },
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
        ) {
            if (filteredParcels.isEmpty()) {
                EmptyParcelsState(
                    hasAnyParcels = parcels.isNotEmpty(),
                    hasSearchQuery = searchQuery.isNotBlank(),
                    selectedTab = selectedTab,
                    onClearSearch = { searchQuery = "" },
                    onAddClick = { onAddClick(null) },
                    onLoadDemo = onLoadDemo,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = filteredParcels,
                        key = { it.id },
                    ) { parcel ->
                        ParcelCard(
                            parcel = parcel,
                            onClick = { onParcelClick(parcel.id) },
                            onArchiveToggle = { onArchiveToggle(parcel.id, !parcel.archived) },
                            onDeleteRequest = { pendingDeleteParcel = parcel },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    pendingDeleteParcel?.let { parcelToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteParcel = null },
            containerColor = PosylkaTheme.colors.cardBg,
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = stringResource(R.string.posylka_delete_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.posylka_delete_message, parcelToDelete.displayTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PosylkaTheme.colors.mutedInk,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteParcel = null
                        onDelete(parcelToDelete.id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = PosylkaTheme.colors.problemRed,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.posylka_action_delete),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteParcel = null }) {
                    Text(text = stringResource(R.string.posylka_action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SearchAndQuickAddRow(
    query: String,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            color = colors.cardBg,
            border = BorderStroke(1.dp, colors.hairline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.mutedInk,
                    modifier = Modifier.size(20.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.posylka_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.posylka_search_clear),
                            tint = colors.mutedInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onAddClick,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.posylka_add_parcel),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterTabsBar(
    selectedTab: ParcelTab,
    activeCount: Int,
    deliveredCount: Int,
    archivedCount: Int,
    onTabSelected: (ParcelTab) -> Unit,
) {
    val colors = PosylkaTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.softSurface,
        border = BorderStroke(1.dp, colors.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ParcelTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val count = when (tab) {
                    ParcelTab.ACTIVE -> activeCount
                    ParcelTab.DELIVERED -> deliveredCount
                    ParcelTab.ARCHIVED -> archivedCount
                }
                val bgColor by animateColorAsState(
                    targetValue = if (selected) colors.cardBg else Color.Transparent,
                    label = "tabBg",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) colors.hairline else Color.Transparent,
                    label = "tabBorder",
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onTabSelected(tab) },
                        ),
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(0.75.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else colors.mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (count > 0) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            colors.hairline
                                        },
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        colors.mutedInk
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardSuggestionBanner(
    trackingNumber: String,
    carrier: Carrier,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    val accent = colors.accentFor(carrier)
    val container = colors.containerFor(carrier)
    val shortTrack = remember(trackingNumber) { formatShortTracking(trackingNumber) }

    Surface(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.cardBg.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = stringResource(R.string.posylka_clipboard_detected, shortTrack),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(carrierNameRes(carrier)),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent,
            ) {
                Text(
                    text = stringResource(R.string.posylka_clipboard_add),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.cardBg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.posylka_clipboard_dismiss),
                    tint = colors.mutedInk,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ParcelCard(
    parcel: Parcel,
    onClick: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PosylkaTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val borderColor = when (parcel.stage) {
        DeliveryStage.ARRIVED_BRANCH -> colors.upAmber.copy(alpha = 0.5f)
        DeliveryStage.PROBLEM -> colors.problemRed.copy(alpha = 0.5f)
        else -> colors.hairline
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.cardBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (colors.isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CarrierBadge(carrier = parcel.carrier)

                    if (parcel.isDemo) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.softSurface,
                        ) {
                            Text(
                                text = stringResource(R.string.posylka_badge_demo),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (parcel.codUah.isNotBlank() && !parcel.archived && parcel.stage != DeliveryStage.DELIVERED) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.upContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.posylka_cod_badge, parcel.codUah),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.upAmber,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.posylka_card_more),
                            tint = colors.mutedInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.cardBg,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (parcel.archived) {
                                            R.string.posylka_action_unarchive
                                        } else {
                                            R.string.posylka_action_archive
                                        },
                                    ),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (parcel.archived) {
                                        Icons.Rounded.Unarchive
                                    } else {
                                        Icons.Rounded.Archive
                                    },
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onArchiveToggle()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.posylka_action_delete),
                                    color = colors.problemRed,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.problemRed,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteRequest()
                            },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = parcel.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (parcel.title.isNotBlank()) {
                    Text(
                        text = parcel.trackingNumber,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            ParcelStatusLine(parcel = parcel)

            val route = parcel.routeSummary
            val showEta = parcel.scheduledDate.isNotBlank() && parcel.stage != DeliveryStage.DELIVERED
            if (route.isNotBlank() || showEta) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (route.isNotBlank()) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = colors.mutedInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = route,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (showEta) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = colors.mutedInk,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = parcel.scheduledDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedInk,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            StageProgressBar(stage = parcel.stage)
        }
    }
}

@Composable
private fun CarrierBadge(carrier: Carrier) {
    val colors = PosylkaTheme.colors
    val accent = colors.accentFor(carrier)
    val container = colors.containerFor(carrier)

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = stringResource(carrierNameRes(carrier)),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ParcelStatusLine(parcel: Parcel) {
    val colors = PosylkaTheme.colors
    val errorText = when (parcel.lastError) {
        null, "" -> null
        ERROR_TOKEN_REQUIRED -> stringResource(R.string.posylka_error_token_required)
        ERROR_UNKNOWN_CARRIER -> stringResource(R.string.posylka_error_unknown_carrier)
        else -> parcel.lastError
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (parcel.statusText.isNotBlank()) {
            Text(
                text = parcel.statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (errorText == null) {
            Text(
                text = stringResource(R.string.posylka_status_pending),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (errorText != null) {
            val isTokenFallback = parcel.lastError == ERROR_TOKEN_REQUIRED
            val isUnknownCarrier = parcel.lastError == ERROR_UNKNOWN_CARRIER
            val tint = when {
                isTokenFallback -> colors.mutedInk
                isUnknownCarrier -> colors.upAmber
                else -> colors.problemRed
            }
            val icon = if (isTokenFallback) Icons.Rounded.Info else Icons.Rounded.WarningAmber
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StageProgressBar(stage: DeliveryStage) {
    val colors = PosylkaTheme.colors
    val stageAccent = colors.accentFor(stage)
    val activeIndex = when (stage) {
        DeliveryStage.UNKNOWN -> -1
        DeliveryStage.CREATED -> 0
        DeliveryStage.IN_TRANSIT -> 1
        DeliveryStage.ARRIVED_BRANCH,
        DeliveryStage.OUT_FOR_DELIVERY,
        -> 2
        DeliveryStage.DELIVERED -> 3
        DeliveryStage.PROBLEM -> 1
    }

    val labels = listOf(
        stringResource(R.string.posylka_stage_created),
        stringResource(R.string.posylka_stage_transit),
        stringResource(R.string.posylka_stage_branch),
        stringResource(R.string.posylka_stage_delivered),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in 0..3) {
                val isReached = activeIndex >= index
                val isCurrent = activeIndex == index

                Box(
                    modifier = Modifier.size(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(stageAccent.copy(alpha = 0.24f)),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 8.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (isReached) stageAccent else colors.hairline),
                    )
                }

                if (index < 3) {
                    val segmentFilled = activeIndex > index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 3.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (segmentFilled) {
                                    stageAccent.copy(alpha = 0.75f)
                                } else {
                                    colors.hairline
                                },
                            ),
                    )
                }
            }
        }

        if (stage == DeliveryStage.PROBLEM) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = colors.problemRed,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.posylka_stage_problem),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.problemRed,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                labels.forEachIndexed { index, label ->
                    val isCurrent = activeIndex == index
                    val isReached = activeIndex >= index
                    val alignment = when (index) {
                        0 -> TextAlign.Start
                        3 -> TextAlign.End
                        else -> TextAlign.Center
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isCurrent -> stageAccent
                            isReached -> colors.mutedInk
                            else -> colors.mutedInk.copy(alpha = 0.6f)
                        },
                        textAlign = alignment,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyParcelsState(
    hasAnyParcels: Boolean,
    hasSearchQuery: Boolean,
    selectedTab: ParcelTab,
    onClearSearch: () -> Unit,
    onAddClick: () -> Unit,
    onLoadDemo: () -> Unit,
) {
    val colors = PosylkaTheme.colors

    val icon: ImageVector
    val titleRes: Int
    val bodyRes: Int

    when {
        hasSearchQuery -> {
            icon = Icons.Rounded.Search
            titleRes = R.string.posylka_empty_search_title
            bodyRes = R.string.posylka_empty_search_body
        }
        !hasAnyParcels -> {
            icon = Icons.Rounded.Inventory2
            titleRes = R.string.posylka_empty_title
            bodyRes = R.string.posylka_empty_body
        }
        selectedTab == ParcelTab.ACTIVE -> {
            icon = Icons.Rounded.LocalShipping
            titleRes = R.string.posylka_empty_active_title
            bodyRes = R.string.posylka_empty_active_body
        }
        selectedTab == ParcelTab.DELIVERED -> {
            icon = Icons.Rounded.DoneAll
            titleRes = R.string.posylka_empty_delivered_title
            bodyRes = R.string.posylka_empty_delivered_body
        }
        else -> {
            icon = Icons.Rounded.Archive
            titleRes = R.string.posylka_empty_archived_title
            bodyRes = R.string.posylka_empty_archived_body
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = colors.softSurface,
            border = BorderStroke(1.dp, colors.hairline),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(bodyRes),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(22.dp))

        when {
            hasSearchQuery -> {
                OutlinedButton(
                    onClick = onClearSearch,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.hairline),
                ) {
                    Text(text = stringResource(R.string.posylka_search_clear))
                }
            }
            !hasAnyParcels -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onAddClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.posylka_add_parcel))
                    }

                    FilledTonalButton(
                        onClick = onLoadDemo,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.posylka_load_demo))
                    }
                }
            }
            selectedTab == ParcelTab.ACTIVE -> {
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.posylka_add_parcel))
                }
            }
        }
    }
}

@StringRes
private fun carrierNameRes(carrier: Carrier): Int = when (carrier) {
    Carrier.NOVA_POSHTA -> R.string.posylka_carrier_nova_poshta
    Carrier.UKRPOSHTA -> R.string.posylka_carrier_ukrposhta
    Carrier.MEEST -> R.string.posylka_carrier_meest
    Carrier.CHINA_INTL -> R.string.posylka_carrier_china_intl
    Carrier.UNKNOWN -> R.string.posylka_carrier_unknown
}

private fun formatShortTracking(trackingNumber: String): String {
    val clean = CarrierDetector.normalize(trackingNumber)
    return if (clean.length > 10) {
        "${clean.take(6)}…${clean.takeLast(4)}"
    } else {
        clean
    }
}
