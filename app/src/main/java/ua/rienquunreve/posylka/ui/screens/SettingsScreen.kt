package ua.rienquunreve.posylka.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import kotlin.math.abs
import ua.rienquunreve.posylka.BuildConfig
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.data.prefs.AppSettings
import ua.rienquunreve.posylka.domain.model.ThemeMode
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

private const val URL_RIENQUUNREVE = "https://rienquunreve.com"
private const val URL_GITHUB_REPO = "https://github.com/ArtemJabko/posylka"
private const val LABEL_RIENQUUNREVE = "rienquunreve.com"
private const val LABEL_GITHUB_REPO = "github.com/ArtemJabko/posylka"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onSyncIntervalChange: (Int) -> Unit,
    onSaveNovaPoshtaKey: (String) -> Unit,
    onSaveUkrposhtaToken: (String) -> Unit,
    onSaveMeestToken: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLanguageChange: ((String) -> Unit)? = null,
) {
    val colors = PosylkaTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = checkNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            onNotificationsEnabledChange(true)
        }
    }

    var selectedLanguage by remember { mutableStateOf(resolveCurrentLanguageTag()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.posylka_settings_title),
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
                    scrolledContainerColor = colors.softSurface,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Appearance & Language
            item(key = "appearance") {
                SettingsSectionCard(
                    title = stringResource(R.string.posylka_settings_section_appearance),
                    icon = Icons.Rounded.Palette,
                    accentColor = colors.npTerracotta,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.posylka_settings_theme_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            WarmSegmentedSelector(
                                options = listOf(
                                    ThemeMode.SYSTEM to stringResource(R.string.posylka_settings_theme_system),
                                    ThemeMode.LIGHT to stringResource(R.string.posylka_settings_theme_light),
                                    ThemeMode.NIGHT to stringResource(R.string.posylka_settings_theme_night),
                                ),
                                selected = settings.themeMode,
                                onSelect = onThemeModeChange,
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(color = colors.hairline)
                            SettingsSwitchRow(
                                title = stringResource(R.string.posylka_settings_dynamic_colors_title),
                                subtitle = stringResource(R.string.posylka_settings_dynamic_colors_subtitle),
                                checked = settings.dynamicColors,
                                onCheckedChange = onDynamicColorsChange,
                            )
                        }

                        HorizontalDivider(color = colors.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = colors.mutedInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.posylka_settings_language_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            WarmSegmentedSelector(
                                options = listOf(
                                    "uk" to stringResource(R.string.posylka_settings_lang_uk),
                                    "en" to stringResource(R.string.posylka_settings_lang_en),
                                    "ru" to stringResource(R.string.posylka_settings_lang_ru),
                                ),
                                selected = selectedLanguage,
                                onSelect = { tag ->
                                    selectedLanguage = tag
                                    if (onLanguageChange != null) {
                                        onLanguageChange(tag)
                                    } else {
                                        AppCompatDelegate.setApplicationLocales(
                                            LocaleListCompat.forLanguageTags(tag),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 2. Notifications & Background Sync
            item(key = "notifications_sync") {
                SettingsSectionCard(
                    title = stringResource(R.string.posylka_settings_section_sync),
                    icon = if (settings.notificationsEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsOff
                    },
                    accentColor = colors.upAmber,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.posylka_settings_notifications_title),
                            subtitle = stringResource(R.string.posylka_settings_notifications_subtitle),
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                onNotificationsEnabledChange(enabled)
                                if (enabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !hasNotificationPermission
                                ) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                }
                            },
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            NotificationPermissionRow(
                                granted = hasNotificationPermission,
                                onRequestPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    }
                                },
                                onOpenSystemSettings = {
                                    openAppNotificationSettings(context)
                                },
                            )
                        }

                        HorizontalDivider(color = colors.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = colors.mutedInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.posylka_settings_interval_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            WarmSegmentedSelector(
                                options = listOf(
                                    30 to stringResource(R.string.posylka_settings_interval_30m),
                                    60 to stringResource(R.string.posylka_settings_interval_1h),
                                    120 to stringResource(R.string.posylka_settings_interval_2h),
                                    240 to stringResource(R.string.posylka_settings_interval_4h),
                                ),
                                selected = nearestSyncIntervalOption(settings.syncIntervalMinutes),
                                onSelect = onSyncIntervalChange,
                            )
                        }
                    }
                }
            }

            // 3. Carrier API Keys (optional)
            item(key = "api_keys") {
                SettingsSectionCard(
                    title = stringResource(R.string.posylka_settings_section_api_keys),
                    icon = Icons.Rounded.Key,
                    accentColor = colors.meestSage,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.softSurface,
                            border = BorderStroke(1.dp, colors.hairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = colors.mutedInk,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.posylka_settings_api_keys_info),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                )
                            }
                        }

                        CarrierTokenEditor(
                            label = stringResource(R.string.posylka_settings_np_key_label),
                            placeholder = stringResource(R.string.posylka_settings_np_key_hint),
                            dotColor = colors.npTerracotta,
                            savedValue = settings.novaPoshtaApiKey,
                            onSave = onSaveNovaPoshtaKey,
                        )

                        HorizontalDivider(color = colors.hairline)

                        CarrierTokenEditor(
                            label = stringResource(R.string.posylka_settings_up_token_label),
                            placeholder = stringResource(R.string.posylka_settings_up_token_hint),
                            dotColor = colors.upAmber,
                            savedValue = settings.ukrposhtaToken,
                            onSave = onSaveUkrposhtaToken,
                        )

                        HorizontalDivider(color = colors.hairline)

                        CarrierTokenEditor(
                            label = stringResource(R.string.posylka_settings_meest_token_label),
                            placeholder = stringResource(R.string.posylka_settings_meest_token_hint),
                            dotColor = colors.meestSage,
                            savedValue = settings.meestToken,
                            onSave = onSaveMeestToken,
                        )
                    }
                }
            }

            // 4. About
            item(key = "about") {
                SettingsSectionCard(
                    title = stringResource(R.string.posylka_settings_section_about),
                    icon = Icons.Rounded.Info,
                    accentColor = colors.npTerracotta,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.posylka_settings_about_version,
                                    BuildConfig.VERSION_NAME,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.posylka_settings_about_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedInk,
                            )
                        }

                        HorizontalDivider(color = colors.hairline)

                        AboutLinkRow(
                            icon = Icons.Rounded.Public,
                            title = stringResource(R.string.posylka_settings_about_site_title),
                            subtitle = LABEL_RIENQUUNREVE,
                            onClick = { onOpenUrl(URL_RIENQUUNREVE) },
                        )

                        HorizontalDivider(color = colors.hairline)

                        AboutLinkRow(
                            icon = Icons.Rounded.Code,
                            title = stringResource(R.string.posylka_settings_about_github_title),
                            subtitle = LABEL_GITHUB_REPO,
                            onClick = { onOpenUrl(URL_GITHUB_REPO) },
                        )
                    }
                }
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    val colors = PosylkaTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.cardBg,
            border = BorderStroke(1.dp, colors.hairline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = PosylkaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedInk,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun NotificationPermissionRow(
    granted: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    if (granted) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.deliveredContainer,
            border = BorderStroke(1.dp, colors.deliveredSage.copy(alpha = 0.35f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.deliveredSage,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.posylka_settings_notif_permission_granted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenSystemSettings,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.posylka_settings_notif_open_system),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.upContainer,
            border = BorderStroke(1.dp, colors.upAmber.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.posylka_settings_notif_permission_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_settings_notif_permission_grant),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    TextButton(
                        onClick = onOpenSystemSettings,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_settings_notif_open_system),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> WarmSegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = PosylkaTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.softSurface,
        border = BorderStroke(1.dp, colors.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    label = "segment_bg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        colors.mutedInk
                    },
                    label = "segment_fg",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(value) },
                        )
                        .padding(vertical = 9.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun CarrierTokenEditor(
    label: String,
    placeholder: String,
    dotColor: Color,
    savedValue: String,
    onSave: (String) -> Unit,
) {
    val colors = PosylkaTheme.colors
    val focusManager = LocalFocusManager.current
    var draft by rememberSaveable(savedValue) { mutableStateOf(savedValue) }
    var visible by rememberSaveable { mutableStateOf(false) }

    val trimmedDraft = draft.trim()
    val hasUnsavedChanges = trimmedDraft != savedValue.trim()
    val isConfigured = savedValue.isNotBlank()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (isConfigured && !hasUnsavedChanges) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.deliveredContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.deliveredSage,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(R.string.posylka_settings_key_saved_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.deliveredSage,
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedInk,
                )
            },
            visualTransformation = if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = stringResource(
                            R.string.posylka_settings_key_toggle_visibility,
                        ),
                        tint = colors.mutedInk,
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    if (hasUnsavedChanges) {
                        onSave(trimmedDraft)
                    }
                },
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = colors.hairline,
                focusedContainerColor = colors.softSurface.copy(alpha = 0.45f),
                unfocusedContainerColor = colors.softSurface.copy(alpha = 0.3f),
            ),
        )

        if (hasUnsavedChanges || isConfigured) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (draft.isNotEmpty() || isConfigured) {
                    TextButton(
                        onClick = {
                            draft = ""
                            focusManager.clearFocus()
                            if (isConfigured) {
                                onSave("")
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_action_clear),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedInk,
                        )
                    }
                }
                if (hasUnsavedChanges) {
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledTonalButton(
                        onClick = {
                            focusManager.clearFocus()
                            onSave(trimmedDraft)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.posylka_action_save),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = PosylkaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedInk,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = colors.mutedInk,
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun resolveCurrentLanguageTag(): String {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    val rawLang = if (!appLocales.isEmpty) {
        appLocales[0]?.language.orEmpty()
    } else {
        Locale.getDefault().language
    }
    return when (rawLang.lowercase(Locale.ROOT)) {
        "en" -> "en"
        "ru" -> "ru"
        else -> "uk"
    }
}

private fun nearestSyncIntervalOption(minutes: Int): Int {
    val options = listOf(30, 60, 120, 240)
    return options.minByOrNull { abs(it - minutes) } ?: 60
}
