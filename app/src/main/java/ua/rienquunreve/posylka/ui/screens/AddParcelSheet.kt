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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

private const val MIN_TRACKING_LENGTH = 6

private val SELECTABLE_CARRIERS = listOf(
    Carrier.NOVA_POSHTA,
    Carrier.UKRPOSHTA,
    Carrier.MEEST,
    Carrier.CHINA_INTL,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddParcelDialog(
    initialTracking: String = "",
    onDismiss: () -> Unit,
    onSave: (trackingNumber: String, carrier: Carrier, title: String, phone: String) -> Unit,
) {
    val colors = PosylkaTheme.colors
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var trackingInput by rememberSaveable(initialTracking) {
        mutableStateOf(CarrierDetector.normalize(initialTracking))
    }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var manualCarrier by rememberSaveable(initialTracking) { mutableStateOf<Carrier?>(null) }
    var showValidationError by rememberSaveable { mutableStateOf(false) }

    val normalizedTracking = remember(trackingInput) {
        CarrierDetector.normalize(trackingInput)
    }
    val detectedCarrier = remember(normalizedTracking) {
        CarrierDetector.detect(normalizedTracking)
    }
    val effectiveCarrier = manualCarrier ?: detectedCarrier
    val isTrackingTooShort = normalizedTracking.isNotEmpty() && normalizedTracking.length < MIN_TRACKING_LENGTH

    fun attemptSave() {
        if (normalizedTracking.length < MIN_TRACKING_LENGTH || effectiveCarrier == Carrier.UNKNOWN) {
            showValidationError = true
            return
        }
        val recipientPhone = if (effectiveCarrier == Carrier.NOVA_POSHTA) {
            phoneInput.trim()
        } else {
            ""
        }
        onSave(
            normalizedTracking,
            effectiveCarrier,
            titleInput.trim(),
            recipientPhone,
        )
    }

    fun pasteFromClipboard() {
        val rawText = clipboardManager.getText()?.text.orEmpty()
        if (rawText.isBlank()) return
        val extracted = CarrierDetector.extractFromText(rawText)
        trackingInput = extracted?.first ?: CarrierDetector.normalize(rawText).take(32)
        manualCarrier = null
        showValidationError = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardBg,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.hairline)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.posylka_add_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.posylka_add_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedInk,
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.posylka_action_close),
                        tint = colors.mutedInk,
                    )
                }
            }

            OutlinedTextField(
                value = trackingInput,
                onValueChange = { updated ->
                    trackingInput = updated
                    showValidationError = false
                    if (updated.isBlank()) {
                        manualCarrier = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.posylka_field_tracking_label)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.posylka_field_tracking_placeholder),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                isError = showValidationError && (normalizedTracking.isEmpty() || isTrackingTooShort),
                supportingText = {
                    when {
                        showValidationError && normalizedTracking.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.posylka_add_error_empty_track),
                                color = colors.problemRed,
                            )
                        }
                        showValidationError && isTrackingTooShort -> {
                            Text(
                                text = stringResource(R.string.posylka_add_error_short_track),
                                color = colors.problemRed,
                            )
                        }
                        detectedCarrier != Carrier.UNKNOWN && manualCarrier == null -> {
                            Text(
                                text = stringResource(
                                    R.string.posylka_carrier_autodetected,
                                    stringResource(sheetCarrierNameRes(detectedCarrier)),
                                ),
                                color = colors.accentFor(detectedCarrier),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        normalizedTracking.length >= MIN_TRACKING_LENGTH && effectiveCarrier == Carrier.UNKNOWN -> {
                            Text(
                                text = stringResource(R.string.posylka_carrier_select_hint),
                                color = colors.mutedInk,
                            )
                        }
                    }
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (trackingInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    trackingInput = ""
                                    manualCarrier = null
                                    showValidationError = false
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.posylka_action_clear),
                                    tint = colors.mutedInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(onClick = ::pasteFromClipboard) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = stringResource(R.string.posylka_action_paste),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next,
                ),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.posylka_field_carrier_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.mutedInk,
                    )

                    val modeBadgeRes = when {
                        manualCarrier != null -> R.string.posylka_carrier_badge_manual
                        detectedCarrier != Carrier.UNKNOWN -> R.string.posylka_carrier_badge_auto
                        else -> null
                    }
                    if (modeBadgeRes != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.containerFor(effectiveCarrier),
                        ) {
                            Text(
                                text = stringResource(modeBadgeRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentFor(effectiveCarrier),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SELECTABLE_CARRIERS.chunked(2).forEach { rowCarriers ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowCarriers.forEach { carrier ->
                                val selected = effectiveCarrier == carrier
                                CarrierOverrideChip(
                                    carrier = carrier,
                                    selected = selected,
                                    onClick = {
                                        manualCarrier = if (carrier == detectedCarrier) null else carrier
                                        showValidationError = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (showValidationError && effectiveCarrier == Carrier.UNKNOWN && normalizedTracking.length >= MIN_TRACKING_LENGTH) {
                    Text(
                        text = stringResource(R.string.posylka_add_error_select_carrier),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.problemRed,
                    )
                }
            }

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.posylka_field_title_label)) },
                placeholder = { Text(text = stringResource(R.string.posylka_field_title_placeholder)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = colors.mutedInk,
                        modifier = Modifier.size(18.dp),
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = if (effectiveCarrier == Carrier.NOVA_POSHTA) {
                        ImeAction.Next
                    } else {
                        ImeAction.Done
                    },
                ),
                keyboardActions = KeyboardActions(
                    onDone = { attemptSave() },
                ),
            )

            AnimatedVisibility(
                visible = effectiveCarrier == Carrier.NOVA_POSHTA,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.posylka_field_phone_label)) },
                    placeholder = { Text(text = stringResource(R.string.posylka_field_phone_placeholder)) },
                    supportingText = {
                        Text(
                            text = stringResource(R.string.posylka_field_phone_hint),
                            color = colors.mutedInk,
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = colors.npTerracotta,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { attemptSave() },
                    ),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.hairline),
                ) {
                    Text(text = stringResource(R.string.posylka_action_cancel))
                }

                Button(
                    onClick = ::attemptSave,
                    enabled = normalizedTracking.isNotBlank(),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.posylka_add_action_save))
                }
            }
        }
    }
}

@Composable
private fun CarrierOverrideChip(
    carrier: Carrier,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PosylkaTheme.colors
    val accent = colors.accentFor(carrier)
    val container = colors.containerFor(carrier)

    val bgColor by animateColorAsState(
        targetValue = if (selected) container else colors.softSurface,
        label = "carrierChipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else colors.hairline,
        label = "carrierChipBorder",
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.7f)),
                )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(sheetCarrierNameRes(carrier)),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) accent else colors.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@StringRes
private fun sheetCarrierNameRes(carrier: Carrier): Int = when (carrier) {
    Carrier.NOVA_POSHTA -> R.string.posylka_carrier_nova_poshta
    Carrier.UKRPOSHTA -> R.string.posylka_carrier_ukrposhta
    Carrier.MEEST -> R.string.posylka_carrier_meest
    Carrier.CHINA_INTL -> R.string.posylka_carrier_china_intl
    Carrier.UNKNOWN -> R.string.posylka_carrier_unknown
}
