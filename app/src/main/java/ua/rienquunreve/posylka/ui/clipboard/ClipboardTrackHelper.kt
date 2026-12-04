package ua.rienquunreve.posylka.ui.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

/** A recognized tracking number extracted from clipboard text. */
@Immutable
data class DetectedTracking(
    val trackingNumber: String,
    val carrier: Carrier,
) {
    fun toPair(): Pair<String, Carrier> = trackingNumber to carrier
}

/**
 * Privacy-respecting clipboard TTN detector.
 *
 * Never registers background listeners; must only be invoked on explicit user action
 * or when the app window gains foreground focus. Checks [ClipboardManager.hasPrimaryClip]
 * and [ClipboardManager.getPrimaryClipDescription] before reading primary clip text to avoid
 * triggering unnecessary Android 12+ paste notifications for non-text clipboard contents.
 */
object ClipboardTrackHelper {
    const val MAX_CLIPBOARD_TEXT_LENGTH = 4_096

    @Volatile
    private var lastAppCopiedTrackingNumber: String? = null

    /** Safely reads plain or HTML text from the primary clipboard item, or returns `null`. */
    fun readClipboardText(context: Context): String? {
        return try {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
            if (!clipboard.hasPrimaryClip()) return null
            val description = clipboard.primaryClipDescription ?: return null
            if (!isSupportedTextDescription(description)) return null

            val clip = clipboard.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            val item = clip.getItemAt(0) ?: return null
            val text = item.text?.toString()?.takeIf { it.isNotBlank() }
                ?: item.htmlText?.takeIf { it.isNotBlank() }
                ?: return null
            if (text.length > MAX_CLIPBOARD_TEXT_LENGTH) return null
            text
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    /**
     * Pure extraction helper that runs [CarrierDetector.extractFromText] and ignores tracking
     * numbers already present in [existingTrackingNumbers] or [dismissedTrackingNumbers].
     */
    fun detectInText(
        text: String?,
        existingTrackingNumbers: Set<String> = emptySet(),
        dismissedTrackingNumbers: Set<String> = emptySet(),
    ): DetectedTracking? {
        if (text.isNullOrBlank() || text.length > MAX_CLIPBOARD_TEXT_LENGTH) return null
        val (trackingNumber, carrier) = CarrierDetector.extractFromText(text) ?: return null

        val alreadyTracked = existingTrackingNumbers.any {
            CarrierDetector.normalize(it) == trackingNumber
        }
        if (alreadyTracked) return null

        val alreadyDismissed = dismissedTrackingNumbers.any {
            CarrierDetector.normalize(it) == trackingNumber
        }
        if (alreadyDismissed) return null

        return DetectedTracking(
            trackingNumber = trackingNumber,
            carrier = carrier,
        )
    }

    /**
     * Reads the system clipboard safely and returns a [DetectedTracking] candidate if a new
     * Ukrainian carrier tracking number is found, or `null` otherwise.
     */
    fun readTrackingCandidate(
        context: Context,
        existingTrackingNumbers: Set<String> = emptySet(),
        dismissedTrackingNumbers: Set<String> = emptySet(),
        ignoreLastAppCopied: Boolean = true,
    ): DetectedTracking? {
        val text = readClipboardText(context) ?: return null
        val candidate = detectInText(
            text = text,
            existingTrackingNumbers = existingTrackingNumbers,
            dismissedTrackingNumbers = dismissedTrackingNumbers,
        ) ?: return null
        if (ignoreLastAppCopied && candidate.trackingNumber == lastAppCopiedTrackingNumber) {
            return null
        }
        return candidate
    }

    /**
     * Convenience wrapper returning `(normalizedTrackingNumber, carrier)` pair directly for
     * callers such as `ParcelsListScreen`.
     */
    fun readTrackingPair(
        context: Context,
        existingTrackingNumbers: Set<String> = emptySet(),
        dismissedTrackingNumbers: Set<String> = emptySet(),
        ignoreLastAppCopied: Boolean = true,
    ): Pair<String, Carrier>? = readTrackingCandidate(
        context = context,
        existingTrackingNumbers = existingTrackingNumbers,
        dismissedTrackingNumbers = dismissedTrackingNumbers,
        ignoreLastAppCopied = ignoreLastAppCopied,
    )?.toPair()

    /**
     * Copies [trackingNumber] to the system clipboard and records it so the foreground
     * clipboard banner will not immediately suggest re-adding what the user copied in-app.
     */
    fun copyTrackingNumber(
        context: Context,
        trackingNumber: String,
        label: String = trackingNumber,
    ): Boolean {
        val normalized = CarrierDetector.normalize(trackingNumber)
        if (normalized.isNotEmpty()) {
            lastAppCopiedTrackingNumber = normalized
        }
        return try {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, trackingNumber))
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun isSupportedTextDescription(description: ClipDescription): Boolean =
        description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) ||
            description.hasMimeType("text/*")
}

/** State holder for the foreground clipboard TTN suggestion banner. */
@Stable
class ClipboardCandidateState internal constructor(
    private val refreshProvider: () -> DetectedTracking?,
    private val onDismissTracking: (String) -> Unit,
) {
    var candidate: DetectedTracking? by mutableStateOf(null)
        internal set

    /** Explicitly checks the clipboard on user action. */
    fun refresh() {
        candidate = refreshProvider()
    }

    /** Dismisses (or consumes after adding) the current clipboard suggestion for this session. */
    fun dismiss() {
        candidate?.let { onDismissTracking(it.trackingNumber) }
        candidate = null
    }
}

private val StringSetSaver: Saver<Set<String>, String> = Saver(
    save = { values -> values.joinToString("\n") },
    restore = { raw -> if (raw.isEmpty()) emptySet() else raw.split('\n').toSet() },
)

/**
 * Observes foreground window focus and checks the clipboard via [ClipboardTrackHelper] only when
 * the app window is actively focused in the foreground (never in the background).
 */
@Composable
fun rememberClipboardTrackingCandidate(
    existingTrackingNumbers: Set<String>,
    enabled: Boolean = true,
): ClipboardCandidateState {
    val context = LocalContext.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val existingNormalized = remember(existingTrackingNumbers) {
        existingTrackingNumbers.mapTo(HashSet(existingTrackingNumbers.size)) {
            CarrierDetector.normalize(it)
        }
    }
    val dismissedState = rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    val existingState = rememberUpdatedState(existingNormalized)

    val state = remember(context, dismissedState) {
        ClipboardCandidateState(
            refreshProvider = {
                ClipboardTrackHelper.readTrackingCandidate(
                    context = context,
                    existingTrackingNumbers = existingState.value,
                    dismissedTrackingNumbers = dismissedState.value,
                    ignoreLastAppCopied = false,
                )
            },
            onDismissTracking = { trackingNumber ->
                dismissedState.value =
                    dismissedState.value + CarrierDetector.normalize(trackingNumber)
            },
        )
    }

    LaunchedEffect(enabled, isWindowFocused) {
        if (!enabled) {
            state.candidate = null
            return@LaunchedEffect
        }
        if (isWindowFocused) {
            state.candidate = ClipboardTrackHelper.readTrackingCandidate(
                context = context,
                existingTrackingNumbers = existingState.value,
                dismissedTrackingNumbers = dismissedState.value,
                ignoreLastAppCopied = true,
            )
        }
    }

    val dismissed = dismissedState.value
    LaunchedEffect(existingNormalized, dismissed) {
        val current = state.candidate ?: return@LaunchedEffect
        if (current.trackingNumber in existingNormalized || current.trackingNumber in dismissed) {
            state.candidate = null
        }
    }

    return state
}

/**
 * Warm pastel-paper 1-tap banner offering to add a tracking number detected in the clipboard.
 */
@Composable
fun ClipboardTrackBanner(
    detected: DetectedTracking,
    onAdd: (DetectedTracking) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PosylkaTheme.colors
    val carrierAccent = colors.accentFor(detected.carrier)
    val carrierContainer = colors.containerFor(detected.carrier)
    val carrierLabel = stringResource(carrierNameRes(detected.carrier))

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.hairline),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(carrierContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = carrierAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.posylka_clipboard_banner_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$carrierLabel · ${detected.trackingNumber}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.posylka_clipboard_dismiss),
                        tint = colors.mutedInk,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = { onAdd(detected) },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.posylka_clipboard_add),
                        style = MaterialTheme.typography.labelLarge,
                    )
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
