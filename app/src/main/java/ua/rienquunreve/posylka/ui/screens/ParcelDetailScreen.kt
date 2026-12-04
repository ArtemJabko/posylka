package ua.rienquunreve.posylka.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import ua.rienquunreve.posylka.BuildConfig
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.data.repo.ParcelsRepository
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.TrackingEvent
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParcelDetailScreen(
    parcel: Parcel,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCopyTracking: () -> Unit,
    onShareTracking: () -> Unit,
    onOpenOfficialWeb: (String) -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PosylkaTheme.colors
    var showDeleteDialog by remember { mutableStateOf(false) }

    val officialUrl = remember(parcel.carrier, parcel.trackingNumber) {
        CarrierDetector.officialWebUrl(parcel.carrier, parcel.trackingNumber)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = parcel.displayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.posylka_action_refresh),
                            )
                        }
                    }
                    IconButton(onClick = onArchiveToggle) {
                        Icon(
                            imageVector = if (parcel.archived) {
                                Icons.Rounded.Unarchive
                            } else {
                                Icons.Rounded.Archive
                            },
                            contentDescription = stringResource(
                                if (parcel.archived) {
                                    R.string.posylka_action_unarchive
                                } else {
                                    R.string.posylka_action_archive
                                },
                            ),
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.posylka_action_delete),
                            tint = colors.problemRed,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = colors.softSurface,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero") {
                HeroStatusCard(
                    parcel = parcel,
                    onCopyTracking = onCopyTracking,
                    onShareTracking = onShareTracking,
                )
            }

            val officialWebPreferred = isOfficialWebPreferred(parcel)
            val lastError = parcel.lastError
            if (!officialWebPreferred && !lastError.isNullOrBlank()) {
                item(key = "notice") {
                    ParcelNoticeCard(
                        lastError = lastError,
                        onRetry = onRefresh,
                    )
                }
            }

            item(key = "actions") {
                ParcelActionsBlock(
                    parcel = parcel,
                    officialUrl = officialUrl,
                    onOpenOfficialWeb = onOpenOfficialWeb,
                    onCopyTracking = onCopyTracking,
                    onShareTracking = onShareTracking,
                )
            }

            val hasRouteDetails = parcel.cityFrom.isNotBlank() ||
                parcel.cityTo.isNotBlank() ||
                parcel.branchTo.isNotBlank() ||
                parcel.phone.isNotBlank()
            if (hasRouteDetails) {
                item(key = "route") {
                    RouteAndBranchCard(parcel = parcel)
                }
            }

            val hasMetrics = parcel.weightKg.isNotBlank() ||
                parcel.costUah.isNotBlank() ||
                parcel.codUah.isNotBlank()
            if (hasMetrics) {
                item(key = "metrics") {
                    ParcelMetricChips(parcel = parcel)
                }
            }

            item(key = "timeline") {
                ScrapbookTimelineSection(events = parcel.events)
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.cardBg,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = colors.mutedInk,
            title = {
                Text(
                    text = stringResource(R.string.posylka_detail_delete_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.posylka_detail_delete_body, parcel.displayTitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.problemRed),
                ) {
                    Text(text = stringResource(R.string.posylka_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = stringResource(R.string.posylka_action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HeroStatusCard(
    parcel: Parcel,
    onCopyTracking: () -> Unit,
    onShareTracking: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    val stageAccent = colors.accentFor(parcel.stage)
    val stageContainer = colors.containerFor(parcel.stage)
    val carrierAccent = colors.accentFor(parcel.carrier)
    val carrierContainer = colors.containerFor(parcel.carrier)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.hairline),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle paper tape top accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(stageAccent.copy(alpha = 0.85f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CarrierPill(
                        label = carrierLabel(parcel.carrier),
                        accent = carrierAccent,
                        container = carrierContainer,
                    )
                    if (parcel.isDemo) {
                        SmallTagPill(
                            text = stringResource(R.string.posylka_badge_demo),
                            containerColor = colors.softSurface,
                            contentColor = colors.mutedInk,
                        )
                    }
                    if (parcel.archived) {
                        SmallTagPill(
                            text = stringResource(R.string.posylka_badge_archived),
                            containerColor = colors.softSurface,
                            contentColor = colors.mutedInk,
                        )
                    }
                }

                // Stage badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = stageContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = stageIcon(parcel.stage),
                            contentDescription = null,
                            tint = stageAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stageLabel(parcel.stage),
                            style = MaterialTheme.typography.labelMedium,
                            color = stageAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Main status text
                Text(
                    text = parcel.statusText.ifBlank { stageLabel(parcel.stage) },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                // 4-step delivery progress bar
                DeliveryProgressSteps(stage = parcel.stage)

                HorizontalDivider(color = colors.hairline)

                // Tracking number + Copy / Share icon buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_detail_tracking_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedInk,
                        )
                        Text(
                            text = parcel.trackingNumber,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(
                            onClick = onCopyTracking,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.softSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.posylka_action_copy),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FilledTonalIconButton(
                            onClick = onShareTracking,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.softSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.posylka_action_share),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (parcel.scheduledDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = colors.mutedInk,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(
                                R.string.posylka_detail_scheduled_date,
                                parcel.scheduledDate,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Text(
                    text = if (parcel.lastUpdatedMs > 0L) {
                        stringResource(
                            R.string.posylka_detail_last_updated,
                            formatLastUpdated(parcel.lastUpdatedMs),
                        )
                    } else {
                        stringResource(R.string.posylka_detail_never_updated)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedInk,
                )
            }
        }
    }
}

@Composable
private fun DeliveryProgressSteps(stage: DeliveryStage) {
    val colors = PosylkaTheme.colors
    val activeStep = when (stage) {
        DeliveryStage.CREATED -> 0
        DeliveryStage.IN_TRANSIT, DeliveryStage.OUT_FOR_DELIVERY -> 1
        DeliveryStage.ARRIVED_BRANCH -> 2
        DeliveryStage.DELIVERED -> 3
        DeliveryStage.PROBLEM -> 1
        DeliveryStage.UNKNOWN -> -1
    }
    val activeColor = colors.accentFor(stage)
    val labels = listOf(
        stringResource(R.string.posylka_detail_progress_created),
        stringResource(R.string.posylka_detail_progress_transit),
        stringResource(R.string.posylka_detail_progress_branch),
        stringResource(R.string.posylka_detail_progress_delivered),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.indices.forEach { index ->
                val isCompleted = index <= activeStep
                val dotColor = when {
                    stage == DeliveryStage.PROBLEM && index == activeStep -> colors.problemRed
                    isCompleted -> activeColor
                    else -> colors.hairline
                }
                Box(
                    modifier = Modifier
                        .size(if (index == activeStep) 12.dp else 9.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                if (index < labels.lastIndex) {
                    val segmentFilled = index < activeStep
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (segmentFilled) activeColor else colors.hairline),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            labels.forEachIndexed { index, label ->
                val isCurrent = index == activeStep
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrent) MaterialTheme.colorScheme.onSurface else colors.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ParcelNoticeCard(
    lastError: String,
    onRetry: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    when (lastError) {
        ParcelsRepository.ERROR_UNKNOWN_CARRIER -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.softSurface,
                border = BorderStroke(1.dp, colors.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = colors.mutedInk,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.posylka_detail_unknown_carrier_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        else -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.problemContainer,
                border = BorderStroke(1.dp, colors.problemRed.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.problemRed,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_detail_error_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        )
                    }
                    TextButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.problemRed),
                    ) {
                        Text(text = stringResource(R.string.posylka_detail_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun ParcelActionsBlock(
    parcel: Parcel,
    officialUrl: String,
    onOpenOfficialWeb: (String) -> Unit,
    onCopyTracking: () -> Unit,
    onShareTracking: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    val officialWebPreferred = isOfficialWebPreferred(parcel)
    val emphasizeOfficialWeb = officialWebPreferred ||
        parcel.lastError == ParcelsRepository.ERROR_UNKNOWN_CARRIER
    val buttonLabel = officialWebButtonLabel(parcel.carrier)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (officialWebPreferred) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.containerFor(parcel.carrier),
                border = BorderStroke(1.dp, colors.accentFor(parcel.carrier).copy(alpha = 0.3f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.accentFor(parcel.carrier),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.posylka_detail_official_web_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        )
                    }
                    Button(
                        onClick = { onOpenOfficialWeb(officialUrl) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        } else if (emphasizeOfficialWeb) {
            Button(
                onClick = { onOpenOfficialWeb(officialUrl) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        } else {
            FilledTonalButton(
                onClick = { onOpenOfficialWeb(officialUrl) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.containerFor(parcel.carrier),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(1.dp, colors.accentFor(parcel.carrier).copy(alpha = 0.35f)),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = colors.accentFor(parcel.carrier),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onCopyTracking,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.hairline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.cardBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.posylka_action_copy),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            OutlinedButton(
                onClick = onShareTracking,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.hairline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.cardBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.posylka_action_share),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun RouteAndBranchCard(parcel: Parcel) {
    val colors = PosylkaTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalShipping,
                    contentDescription = null,
                    tint = colors.accentFor(parcel.carrier),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.posylka_detail_route_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (parcel.cityFrom.isNotBlank() || parcel.cityTo.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (parcel.cityFrom.isNotBlank()) {
                        RouteEndpoint(
                            label = stringResource(R.string.posylka_detail_route_from),
                            value = parcel.cityFrom,
                            dotColor = colors.deliveredSage,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (parcel.cityFrom.isNotBlank() && parcel.cityTo.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(colors.hairline),
                        )
                    }
                    if (parcel.cityTo.isNotBlank()) {
                        RouteEndpoint(
                            label = stringResource(R.string.posylka_detail_route_to),
                            value = parcel.cityTo,
                            dotColor = colors.npTerracotta,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (parcel.branchTo.isNotBlank()) {
                HorizontalDivider(color = colors.hairline)
                DetailInfoRow(
                    icon = Icons.Rounded.Storefront,
                    label = stringResource(R.string.posylka_detail_branch_label),
                    value = parcel.branchTo,
                )
            }

            if (parcel.phone.isNotBlank()) {
                HorizontalDivider(color = colors.hairline)
                DetailInfoRow(
                    icon = Icons.Rounded.Phone,
                    label = stringResource(R.string.posylka_detail_phone_label),
                    value = parcel.phone,
                )
            }
        }
    }
}

@Composable
private fun RouteEndpoint(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = PosylkaTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = PosylkaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.mutedInk,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParcelMetricChips(parcel: Parcel) {
    val colors = PosylkaTheme.colors

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (parcel.weightKg.isNotBlank()) {
            MetricInfoChip(
                icon = Icons.Rounded.Scale,
                label = stringResource(R.string.posylka_detail_weight_label),
                value = stringResource(R.string.posylka_detail_weight_value, parcel.weightKg),
                containerColor = colors.cardBg,
                borderColor = colors.hairline,
                accentColor = colors.deliveredSage,
            )
        }
        if (parcel.costUah.isNotBlank()) {
            MetricInfoChip(
                icon = Icons.Rounded.ReceiptLong,
                label = stringResource(R.string.posylka_detail_cost_label),
                value = stringResource(R.string.posylka_detail_cost_value, parcel.costUah),
                containerColor = colors.cardBg,
                borderColor = colors.hairline,
                accentColor = colors.npTerracotta,
            )
        }
        if (parcel.codUah.isNotBlank()) {
            MetricInfoChip(
                icon = Icons.Rounded.Payments,
                label = stringResource(R.string.posylka_detail_cod_label),
                value = stringResource(R.string.posylka_detail_cod_value, parcel.codUah),
                containerColor = colors.upContainer,
                borderColor = colors.upAmber.copy(alpha = 0.45f),
                accentColor = colors.upAmber,
            )
        }
    }
}

@Composable
private fun MetricInfoChip(
    icon: ImageVector,
    label: String,
    value: String,
    containerColor: Color,
    borderColor: Color,
    accentColor: Color,
) {
    val colors = PosylkaTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedInk,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ScrapbookTimelineSection(events: List<TrackingEvent>) {
    val colors = PosylkaTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.posylka_detail_timeline_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (events.isNotEmpty()) {
                SmallTagPill(
                    text = events.size.toString(),
                    containerColor = colors.softSurface,
                    contentColor = colors.mutedInk,
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.cardBg,
            border = BorderStroke(1.dp, colors.hairline),
        ) {
            if (events.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = colors.mutedInk,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.posylka_detail_timeline_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    events.forEachIndexed { index, event ->
                        ScrapbookTimelineRow(
                            event = event,
                            isFirst = index == 0,
                            isLast = index == events.lastIndex,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrapbookTimelineRow(
    event: TrackingEvent,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val colors = PosylkaTheme.colors
    val dotColor = when (event.stage) {
        DeliveryStage.DELIVERED -> colors.deliveredSage
        DeliveryStage.ARRIVED_BRANCH -> colors.upAmber
        DeliveryStage.IN_TRANSIT, DeliveryStage.OUT_FOR_DELIVERY -> colors.transitPeach
        DeliveryStage.PROBLEM -> colors.problemRed
        DeliveryStage.CREATED -> colors.deliveredSage.copy(alpha = 0.65f)
        DeliveryStage.UNKNOWN -> colors.mutedInk
    }
    val dotStrokeColor = when (event.stage) {
        DeliveryStage.IN_TRANSIT, DeliveryStage.OUT_FOR_DELIVERY -> colors.npTerracotta
        else -> dotColor
    }
    val lineColor = colors.hairline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        // Left scrapbook dot & vertical connector rail
        Box(
            modifier = Modifier
                .width(26.dp)
                .fillMaxHeight()
                .drawBehind {
                    val centerX = size.width / 2f
                    val dotCenterY = 9.dp.toPx()
                    val strokePx = 2.dp.toPx()
                    val dotRadius = if (isFirst) 5.5.dp.toPx() else 4.5.dp.toPx()

                    if (!isFirst) {
                        drawLine(
                            color = lineColor,
                            start = Offset(centerX, 0f),
                            end = Offset(centerX, (dotCenterY - dotRadius - 2.dp.toPx()).coerceAtLeast(0f)),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (!isLast) {
                        drawLine(
                            color = lineColor,
                            start = Offset(centerX, dotCenterY + dotRadius + 2.dp.toPx()),
                            end = Offset(centerX, size.height),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (isFirst) {
                        drawCircle(
                            color = dotStrokeColor.copy(alpha = 0.22f),
                            radius = 10.dp.toPx(),
                            center = Offset(centerX, dotCenterY),
                        )
                    }
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(centerX, dotCenterY),
                    )
                    if (dotStrokeColor != dotColor) {
                        drawCircle(
                            color = dotStrokeColor,
                            radius = dotRadius,
                            center = Offset(centerX, dotCenterY),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                },
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 2.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = event.description.ifBlank { stageLabel(event.stage) },
                style = if (isFirst) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                fontWeight = if (isFirst) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (event.location.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = colors.mutedInk,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk,
                    )
                }
            }

            if (event.timestampText.isNotBlank()) {
                Text(
                    text = event.timestampText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedInk.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun CarrierPill(
    label: String,
    accent: Color,
    container: Color,
) {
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
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SmallTagPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun carrierLabel(carrier: Carrier): String = when (carrier) {
    Carrier.NOVA_POSHTA -> stringResource(R.string.posylka_carrier_nova_poshta)
    Carrier.UKRPOSHTA -> stringResource(R.string.posylka_carrier_ukrposhta)
    Carrier.MEEST -> stringResource(R.string.posylka_carrier_meest)
    Carrier.CHINA_INTL -> stringResource(R.string.posylka_carrier_china_intl)
    Carrier.UNKNOWN -> stringResource(R.string.posylka_carrier_unknown)
}

@Composable
private fun officialWebButtonLabel(carrier: Carrier): String = when (carrier) {
    Carrier.UKRPOSHTA -> stringResource(R.string.posylka_detail_track_ukrposhta)
    Carrier.MEEST -> stringResource(R.string.posylka_detail_track_meest)
    Carrier.NOVA_POSHTA, Carrier.CHINA_INTL, Carrier.UNKNOWN ->
        stringResource(R.string.posylka_detail_open_official_web)
}

private fun isOfficialWebPreferred(parcel: Parcel): Boolean {
    if (parcel.isDemo) return false
    if (parcel.lastError == ParcelsRepository.ERROR_TOKEN_REQUIRED) return true
    val tokenBlank = when (parcel.carrier) {
        Carrier.UKRPOSHTA -> BuildConfig.UKRPOSHTA_BEARER_TOKEN.isBlank()
        Carrier.MEEST -> BuildConfig.MEEST_API_TOKEN.isBlank()
        else -> false
    }
    return tokenBlank && (!parcel.lastError.isNullOrBlank() || parcel.statusText.isBlank())
}

@Composable
private fun stageLabel(stage: DeliveryStage): String = when (stage) {
    DeliveryStage.CREATED -> stringResource(R.string.posylka_stage_created)
    DeliveryStage.IN_TRANSIT -> stringResource(R.string.posylka_stage_in_transit)
    DeliveryStage.ARRIVED_BRANCH -> stringResource(R.string.posylka_stage_arrived_branch)
    DeliveryStage.OUT_FOR_DELIVERY -> stringResource(R.string.posylka_stage_out_for_delivery)
    DeliveryStage.DELIVERED -> stringResource(R.string.posylka_stage_delivered)
    DeliveryStage.PROBLEM -> stringResource(R.string.posylka_stage_problem)
    DeliveryStage.UNKNOWN -> stringResource(R.string.posylka_stage_unknown)
}

private fun stageIcon(stage: DeliveryStage): ImageVector = when (stage) {
    DeliveryStage.DELIVERED -> Icons.Rounded.CheckCircle
    DeliveryStage.ARRIVED_BRANCH -> Icons.Rounded.Storefront
    DeliveryStage.IN_TRANSIT, DeliveryStage.OUT_FOR_DELIVERY -> Icons.Rounded.LocalShipping
    DeliveryStage.PROBLEM -> Icons.Rounded.WarningAmber
    DeliveryStage.CREATED, DeliveryStage.UNKNOWN -> Icons.Rounded.Inventory2
}

private val LAST_UPDATED_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)

private fun formatLastUpdated(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(LAST_UPDATED_FORMATTER)
