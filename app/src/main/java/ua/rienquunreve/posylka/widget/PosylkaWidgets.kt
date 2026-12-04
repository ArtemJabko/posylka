package ua.rienquunreve.posylka.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.room.Room
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.rienquunreve.posylka.MainActivity
import ua.rienquunreve.posylka.PosylkaApp
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.data.db.PosylkaDatabase
import ua.rienquunreve.posylka.data.db.toDomain
import ua.rienquunreve.posylka.data.prefs.AppSettings
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.ThemeMode
import ua.rienquunreve.posylka.ui.theme.NightBg
import ua.rienquunreve.posylka.ui.theme.NightCard
import ua.rienquunreve.posylka.ui.theme.NightInk
import ua.rienquunreve.posylka.ui.theme.NightMuted
import ua.rienquunreve.posylka.ui.theme.NightPeach
import ua.rienquunreve.posylka.ui.theme.NightProblemContainer
import ua.rienquunreve.posylka.ui.theme.NightProblemInk
import ua.rienquunreve.posylka.ui.theme.NightProblemRed
import ua.rienquunreve.posylka.ui.theme.NightSage
import ua.rienquunreve.posylka.ui.theme.NightSageContainer
import ua.rienquunreve.posylka.ui.theme.NightSageInk
import ua.rienquunreve.posylka.ui.theme.NightSlateBlueContainer
import ua.rienquunreve.posylka.ui.theme.NightSlateBlueInk
import ua.rienquunreve.posylka.ui.theme.NightSurface
import ua.rienquunreve.posylka.ui.theme.NightTape
import ua.rienquunreve.posylka.ui.theme.NightTapeContainer
import ua.rienquunreve.posylka.ui.theme.NightTapeInk
import ua.rienquunreve.posylka.ui.theme.NightTerracotta
import ua.rienquunreve.posylka.ui.theme.NightTerracottaContainer
import ua.rienquunreve.posylka.ui.theme.NightTerracottaInk
import ua.rienquunreve.posylka.ui.theme.PaperAmber
import ua.rienquunreve.posylka.ui.theme.PaperAmberInk
import ua.rienquunreve.posylka.ui.theme.PaperAmberSoft
import ua.rienquunreve.posylka.ui.theme.PaperBg
import ua.rienquunreve.posylka.ui.theme.PaperCard
import ua.rienquunreve.posylka.ui.theme.PaperInk
import ua.rienquunreve.posylka.ui.theme.PaperMuted
import ua.rienquunreve.posylka.ui.theme.PaperPeachSoft
import ua.rienquunreve.posylka.ui.theme.PaperProblemInk
import ua.rienquunreve.posylka.ui.theme.PaperProblemRed
import ua.rienquunreve.posylka.ui.theme.PaperProblemSoft
import ua.rienquunreve.posylka.ui.theme.PaperSageDeep
import ua.rienquunreve.posylka.ui.theme.PaperSageInk
import ua.rienquunreve.posylka.ui.theme.PaperSageSoft
import ua.rienquunreve.posylka.ui.theme.PaperSlateBlueInk
import ua.rienquunreve.posylka.ui.theme.PaperSlateBlueSoft
import ua.rienquunreve.posylka.ui.theme.PaperSurface
import ua.rienquunreve.posylka.ui.theme.PaperTerracotta
import ua.rienquunreve.posylka.ui.theme.PaperTerracottaDeep
import ua.rienquunreve.posylka.ui.theme.PaperTerracottaInk

/**
 * Compact 2x2 pastel paper home-screen widget showing the active parcel count
 * and the highest-priority parcel's title and delivery status.
 */
class PosylkaSmallWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadWidgetSnapshot(context, maxItems = 1)
        val palette = buildWidgetPalette(context, snapshot.themeMode, snapshot.dynamicColors)
        provideContent {
            SmallWidgetContent(snapshot = snapshot, palette = palette)
        }
    }
}

class PosylkaSmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PosylkaSmallWidget()
}

/**
 * Medium 4x2 pastel paper home-screen widget displaying up to 3 active parcels
 * with carrier tags and concise delivery statuses.
 */
class PosylkaMediumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadWidgetSnapshot(context, maxItems = 3)
        val palette = buildWidgetPalette(context, snapshot.themeMode, snapshot.dynamicColors)
        provideContent {
            MediumWidgetContent(snapshot = snapshot, palette = palette)
        }
    }
}

class PosylkaMediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PosylkaMediumWidget()
}

/** Safely refreshes all active Posylka home-screen widgets. */
suspend fun updateAllPosylkaWidgets(context: Context) {
    runSafely(Unit) { PosylkaSmallWidget().updateAll(context) }
    runSafely(Unit) { PosylkaMediumWidget().updateAll(context) }
}

private data class WidgetParcelItem(
    val title: String,
    val status: String,
    val carrier: Carrier,
    val carrierTag: String,
    val stage: DeliveryStage,
)

private data class WidgetSnapshot(
    val appName: String,
    val activeCount: Int,
    val activeCountLabel: String,
    val emptyTitle: String,
    val emptyHint: String,
    val items: List<WidgetParcelItem>,
    val themeMode: ThemeMode,
    val dynamicColors: Boolean,
)

private data class WidgetPalette(
    val outerBg: ColorProvider,
    val cardBg: ColorProvider,
    val ink: ColorProvider,
    val mutedInk: ColorProvider,
    val accent: ColorProvider,
    val countPillBg: ColorProvider,
    val countPillInk: ColorProvider,
    val npBg: ColorProvider,
    val npInk: ColorProvider,
    val upBg: ColorProvider,
    val upInk: ColorProvider,
    val meestBg: ColorProvider,
    val meestInk: ColorProvider,
    val cnBg: ColorProvider,
    val cnInk: ColorProvider,
    val unknownBg: ColorProvider,
    val unknownInk: ColorProvider,
    val arrivedAccent: ColorProvider,
    val transitAccent: ColorProvider,
    val deliveredAccent: ColorProvider,
    val problemAccent: ColorProvider,
    val problemSoftBg: ColorProvider,
    val problemInk: ColorProvider,
) {
    fun carrierBg(carrier: Carrier): ColorProvider = when (carrier) {
        Carrier.NOVA_POSHTA -> npBg
        Carrier.UKRPOSHTA -> upBg
        Carrier.MEEST -> meestBg
        Carrier.CHINA_INTL -> cnBg
        Carrier.UNKNOWN -> unknownBg
    }

    fun carrierInk(carrier: Carrier): ColorProvider = when (carrier) {
        Carrier.NOVA_POSHTA -> npInk
        Carrier.UKRPOSHTA -> upInk
        Carrier.MEEST -> meestInk
        Carrier.CHINA_INTL -> cnInk
        Carrier.UNKNOWN -> unknownInk
    }

    fun stageAccent(stage: DeliveryStage): ColorProvider = when (stage) {
        DeliveryStage.ARRIVED_BRANCH -> arrivedAccent
        DeliveryStage.OUT_FOR_DELIVERY -> transitAccent
        DeliveryStage.IN_TRANSIT -> transitAccent
        DeliveryStage.DELIVERED -> deliveredAccent
        DeliveryStage.PROBLEM -> problemAccent
        DeliveryStage.CREATED, DeliveryStage.UNKNOWN -> mutedInk
    }

    fun statusColor(stage: DeliveryStage): ColorProvider = when (stage) {
        DeliveryStage.ARRIVED_BRANCH -> arrivedAccent
        DeliveryStage.PROBLEM -> problemAccent
        DeliveryStage.DELIVERED -> deliveredAccent
        else -> mutedInk
    }
}

@Composable
private fun SmallWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette,
) {
    val openAppAction = actionStartActivity<MainActivity>()
    val topParcel = snapshot.items.firstOrNull()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.outerBg)
            .cornerRadius(20.dp)
            .clickable(openAppAction)
            .padding(12.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = snapshot.appName,
                style = TextStyle(
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .background(palette.countPillBg)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = snapshot.activeCount.toString(),
                    style = TextStyle(
                        color = palette.countPillInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (snapshot.activeCount > 0) {
            Spacer(modifier = GlanceModifier.height(3.dp))
            Text(
                text = snapshot.activeCountLabel,
                style = TextStyle(
                    color = palette.mutedInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .background(palette.cardBg)
                .cornerRadius(14.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (topParcel == null) {
                Text(
                    text = snapshot.emptyTitle,
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = snapshot.emptyHint,
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 2,
                )
            } else {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(palette.carrierBg(topParcel.carrier))
                            .cornerRadius(6.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = topParcel.carrierTag,
                            style = TextStyle(
                                color = palette.carrierInk(topParcel.carrier),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(7.dp)
                            .background(palette.stageAccent(topParcel.stage))
                            .cornerRadius(4.dp),
                    ) {}
                }

                Spacer(modifier = GlanceModifier.height(5.dp))

                Text(
                    text = topParcel.title,
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )

                Spacer(modifier = GlanceModifier.height(2.dp))

                Text(
                    text = topParcel.status,
                    style = TextStyle(
                        color = palette.statusColor(topParcel.stage),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun MediumWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette,
) {
    val openAppAction = actionStartActivity<MainActivity>()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.outerBg)
            .cornerRadius(20.dp)
            .clickable(openAppAction)
            .padding(12.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .background(palette.accent)
                    .cornerRadius(4.dp),
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = snapshot.appName,
                style = TextStyle(
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .background(palette.countPillBg)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = snapshot.activeCountLabel,
                    style = TextStyle(
                        color = palette.countPillInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (snapshot.items.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(palette.cardBg)
                    .cornerRadius(14.dp)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = snapshot.emptyTitle,
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = snapshot.emptyHint,
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 1,
                )
            }
        } else {
            snapshot.items.forEachIndexed { index, parcel ->
                if (index > 0) {
                    Spacer(modifier = GlanceModifier.height(5.dp))
                }
                ParcelWidgetRow(parcel = parcel, palette = palette)
            }
        }
    }
}

@Composable
private fun ParcelWidgetRow(
    parcel: WidgetParcelItem,
    palette: WidgetPalette,
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(palette.cardBg)
            .cornerRadius(12.dp)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .background(palette.carrierBg(parcel.carrier))
                .cornerRadius(7.dp)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = parcel.carrierTag,
                style = TextStyle(
                    color = palette.carrierInk(parcel.carrier),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = parcel.title,
                style = TextStyle(
                    color = palette.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = parcel.status,
                style = TextStyle(
                    color = palette.statusColor(parcel.stage),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        val dotBg = if (parcel.stage == DeliveryStage.PROBLEM) {
            palette.problemSoftBg
        } else {
            palette.stageAccent(parcel.stage)
        }
        val dotSize = if (parcel.stage == DeliveryStage.PROBLEM) 14.dp else 8.dp

        Box(
            modifier = GlanceModifier
                .size(dotSize)
                .background(dotBg)
                .cornerRadius(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (parcel.stage == DeliveryStage.PROBLEM) {
                Text(
                    text = "!",
                    style = TextStyle(
                        color = palette.problemInk,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

private suspend fun loadWidgetSnapshot(
    context: Context,
    maxItems: Int,
): WidgetSnapshot = withContext(Dispatchers.IO) {
    val app = context.applicationContext as? PosylkaApp
    val activeParcels = queryActiveParcelsSafely(context, app)
    val sorted = activeParcels.sortedWith(
        compareBy<Parcel> { stagePriority(it.stage) }
            .thenByDescending { it.lastUpdatedMs }
            .thenByDescending { it.createdAtMs },
    )
    val settings = runSafely(AppSettings()) {
        app?.container?.settings?.current() ?: AppSettings()
    }

    WidgetSnapshot(
        appName = context.getString(R.string.app_name),
        activeCount = sorted.size,
        activeCountLabel = context.getString(R.string.widget_active_count, sorted.size),
        emptyTitle = context.getString(R.string.widget_empty_title),
        emptyHint = context.getString(R.string.widget_empty_hint),
        items = sorted.take(maxItems).map { parcel ->
            WidgetParcelItem(
                title = parcel.displayTitle,
                status = conciseStatus(context, parcel),
                carrier = parcel.carrier,
                carrierTag = carrierShortLabel(context, parcel.carrier),
                stage = parcel.stage,
            )
        },
        themeMode = settings.themeMode,
        dynamicColors = settings.dynamicColors,
    )
}

private suspend fun queryActiveParcelsSafely(
    context: Context,
    app: PosylkaApp?,
): List<Parcel> {
    val existingDb = runSafely<PosylkaDatabase?>(null) { app?.container?.database }
    return runSafely(emptyList()) {
        if (existingDb != null) {
            existingDb.parcelDao().getActive().map { it.toDomain() }
        } else {
            val db = Room.databaseBuilder(
                context.applicationContext,
                PosylkaDatabase::class.java,
                "posylka.db",
            )
                .fallbackToDestructiveMigration()
                .build()
            try {
                db.parcelDao().getActive().map { it.toDomain() }
            } finally {
                db.close()
            }
        }
    }
}

private fun buildWidgetPalette(
    context: Context,
    themeMode: ThemeMode,
    dynamicColors: Boolean,
): WidgetPalette {
    val lightDynamic = if (dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(context)
    } else {
        null
    }
    val darkDynamic = if (dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        null
    }

    return WidgetPalette(
        outerBg = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.surfaceContainer ?: PaperBg,
            night = darkDynamic?.surfaceContainer ?: NightBg,
        ),
        cardBg = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.surfaceContainerLowest ?: PaperCard,
            night = darkDynamic?.surfaceContainerHigh ?: NightCard,
        ),
        ink = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.onSurface ?: PaperInk,
            night = darkDynamic?.onSurface ?: NightInk,
        ),
        mutedInk = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.onSurfaceVariant ?: PaperMuted,
            night = darkDynamic?.onSurfaceVariant ?: NightMuted,
        ),
        accent = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.primary ?: PaperTerracottaDeep,
            night = darkDynamic?.primary ?: NightPeach,
        ),
        countPillBg = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.primaryContainer ?: PaperPeachSoft,
            night = darkDynamic?.primaryContainer ?: NightTerracottaContainer,
        ),
        countPillInk = themedColor(
            themeMode = themeMode,
            light = lightDynamic?.onPrimaryContainer ?: PaperTerracottaInk,
            night = darkDynamic?.onPrimaryContainer ?: NightTerracottaInk,
        ),
        npBg = themedColor(themeMode, PaperPeachSoft, NightTerracottaContainer),
        npInk = themedColor(themeMode, PaperTerracottaInk, NightTerracottaInk),
        upBg = themedColor(themeMode, PaperAmberSoft, NightTapeContainer),
        upInk = themedColor(themeMode, PaperAmberInk, NightTapeInk),
        meestBg = themedColor(themeMode, PaperSageSoft, NightSageContainer),
        meestInk = themedColor(themeMode, PaperSageInk, NightSageInk),
        cnBg = themedColor(themeMode, PaperSlateBlueSoft, NightSlateBlueContainer),
        cnInk = themedColor(themeMode, PaperSlateBlueInk, NightSlateBlueInk),
        unknownBg = themedColor(themeMode, PaperSurface, NightSurface),
        unknownInk = themedColor(themeMode, PaperMuted, NightMuted),
        arrivedAccent = themedColor(themeMode, PaperAmber, NightTape),
        transitAccent = themedColor(themeMode, PaperTerracotta, NightTerracotta),
        deliveredAccent = themedColor(themeMode, PaperSageDeep, NightSage),
        problemAccent = themedColor(themeMode, PaperProblemRed, NightProblemRed),
        problemSoftBg = themedColor(themeMode, PaperProblemSoft, NightProblemContainer),
        problemInk = themedColor(themeMode, PaperProblemInk, NightProblemInk),
    )
}

private fun themedColor(
    themeMode: ThemeMode,
    light: Color,
    night: Color,
): ColorProvider = when (themeMode) {
    ThemeMode.LIGHT -> DayNightColorProvider(day = light, night = light)
    ThemeMode.NIGHT -> DayNightColorProvider(day = night, night = night)
    ThemeMode.SYSTEM -> DayNightColorProvider(day = light, night = night)
}

private fun stagePriority(stage: DeliveryStage): Int = when (stage) {
    DeliveryStage.ARRIVED_BRANCH -> 0
    DeliveryStage.OUT_FOR_DELIVERY -> 1
    DeliveryStage.PROBLEM -> 2
    DeliveryStage.IN_TRANSIT -> 3
    DeliveryStage.CREATED -> 4
    DeliveryStage.UNKNOWN -> 5
    DeliveryStage.DELIVERED -> 6
}

private fun carrierShortLabel(context: Context, carrier: Carrier): String = when (carrier) {
    Carrier.NOVA_POSHTA -> context.getString(R.string.carrier_short_np)
    Carrier.UKRPOSHTA -> context.getString(R.string.carrier_short_up)
    Carrier.MEEST -> context.getString(R.string.carrier_short_meest)
    Carrier.CHINA_INTL -> context.getString(R.string.carrier_short_cn)
    Carrier.UNKNOWN -> context.getString(R.string.carrier_short_unknown)
}

private fun conciseStatus(context: Context, parcel: Parcel): String {
    val cleanStatus = parcel.statusText.trim()
    if (cleanStatus.isNotEmpty()) return cleanStatus
    return when (parcel.stage) {
        DeliveryStage.CREATED -> context.getString(R.string.stage_created)
        DeliveryStage.IN_TRANSIT -> context.getString(R.string.stage_in_transit)
        DeliveryStage.ARRIVED_BRANCH -> context.getString(R.string.stage_arrived_branch)
        DeliveryStage.OUT_FOR_DELIVERY -> context.getString(R.string.stage_out_for_delivery)
        DeliveryStage.DELIVERED -> context.getString(R.string.stage_delivered)
        DeliveryStage.PROBLEM -> context.getString(R.string.stage_problem)
        DeliveryStage.UNKNOWN -> context.getString(R.string.stage_unknown)
    }
}

private inline fun <T> runSafely(fallback: T, block: () -> T): T = try {
    block()
} catch (ce: CancellationException) {
    throw ce
} catch (_: Exception) {
    fallback
}
