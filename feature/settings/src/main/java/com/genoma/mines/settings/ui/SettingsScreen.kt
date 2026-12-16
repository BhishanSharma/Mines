package com.genoma.mines.settings.ui
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.genoma.mines.core.ui.components.ScreenTopBar
import com.genoma.mines.core.theme.MinesPreviews
import com.genoma.mines.core.ui.components.ScreenSurface
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.genoma.mines.core.theme.MinesTheme

private const val PRIVACY_POLICY_URL = "https://mines.genoma.in/privacy-policy/"

private object SettingsSpacing {
    val screenHorizontal = 16.dp
    val screenTop = 16.dp
    val screenBottom = 16.dp
    val barToContent = 20.dp
    val rowGap = 10.dp
}

@Composable
fun SettingsScreen(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    themePreference: ThemePreference,
    isSignedIn: Boolean,
    userName: String?,
    onSoundToggle: (Boolean) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onThemePreferenceChange: (ThemePreference) -> Unit,
    onFeedbackClick: () -> Unit,
    onSignOut: () -> Unit,
    onSignInClick: () -> Unit,
    onDeleteAccount: () -> Unit,
    isDeletingAccount: Boolean = false,
    onHowToPlayClick: () -> Unit,
    onBack: () -> Unit,
    // Shown only where a consent message applies (UMP privacy options).
    onPrivacyOptionsClick: (() -> Unit)? = null,
    onWalletHistoryClick: (() -> Unit)? = null,
    deleteAccountEnabled: Boolean = true
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val appVersion = getInstalledAppVersion(context)

    val canShowDeleteAccount = isSignedIn && deleteAccountEnabled
    var showDeleteConfirmation by remember(canShowDeleteAccount) {
        mutableStateOf(false)
    }

    ScreenSurface(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SettingsSpacing.screenHorizontal)
                .padding(
                    bottom = SettingsSpacing.screenBottom
                )
        ) {

            ScreenTopBar(
                title = "Settings",
                onBack = onBack,
                horizontalInset = false
            )

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.barToContent
                )
            )

            // Account
            Text(
                text = "ACCOUNT",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(SettingsSpacing.rowGap))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isSignedIn) {
                                userName ?: "Signed in"
                            } else {
                                "Playing as Guest"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = if (isSignedIn) {
                                "Google account"
                            } else {
                                "Not signed in"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isSignedIn) {
                        TextButton(
                            onClick = onSignOut
                        ) {
                            Text("Sign out")
                        }
                    } else {
                        TextButton(
                            onClick = onSignInClick
                        ) {
                            Text("Sign in")
                        }
                    }
                }
            }

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.barToContent
                )
            )

            // Theme (pick one)
            Text(
                text = "THEME",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.rowGap
                )
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(
                    SettingsSpacing.rowGap
                )
            ) {

                ThemeToggle(
                    selected = themePreference,
                    onSelect = onThemePreferenceChange
                )
            }

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.barToContent
                )
            )

            // Sound & haptics (on/off switches)
            Text(
                text = "SOUND & HAPTICS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.rowGap
                )
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(
                    SettingsSpacing.rowGap
                )
            ) {

                // Sound
                SettingToggleRow(
                    icon = if (soundEnabled) {
                        Icons.AutoMirrored.Filled.VolumeUp
                    } else {
                        Icons.AutoMirrored.Filled.VolumeOff
                    },
                    title = "Sound",
                    subtitle = "Play sound effects on taps and mines",
                    checked = soundEnabled,
                    onCheckedChange = onSoundToggle
                )

                // Haptics
                SettingToggleRow(
                    icon = Icons.Filled.Vibration,
                    title = "Haptics",
                    subtitle = "Vibrate on reveal, flag, and game over",
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsToggle
                )
            }

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.barToContent
                )
            )

            // About App
            Text(
                text = "ABOUT APP",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(
                modifier = Modifier.height(
                    SettingsSpacing.rowGap
                )
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(
                    SettingsSpacing.rowGap
                )
            ) {

                SettingActionRow(
                    icon = Icons.AutoMirrored.Filled.Help,
                    title = "How to Play",
                    subtitle = "Learn how to play Minesweeper",
                    onClick = onHowToPlayClick
                )

                // Feedback
                SettingActionRow(
                    icon = Icons.Filled.Feedback,
                    title = "Feedback",
                    subtitle = "Share your feedback about the app",
                    onClick = onFeedbackClick
                )

                if (onWalletHistoryClick != null) {
                    SettingActionRow(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "Wallet history",
                        subtitle = "Recent Coins, Gems and Lives changes",
                        onClick = onWalletHistoryClick
                    )
                }

                if (onPrivacyOptionsClick != null) {
                    SettingActionRow(
                        icon = Icons.Filled.PrivacyTip,
                        title = "Privacy options",
                        subtitle = "Review or change your ad consent choices",
                        onClick = onPrivacyOptionsClick
                    )
                }

                SettingActionRow(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Read how Mines handles your data",
                    onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) }
                )

                // Version
                SettingInfoRow(
                    icon = Icons.Filled.Info,
                    title = "App version",
                    value = appVersion
                )
            }

            if (canShowDeleteAccount) {

                Spacer(
                    modifier = Modifier.height(
                        SettingsSpacing.barToContent
                    )
                )

                // Danger Zone
                Text(
                    text = "DANGER ZONE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )

                Spacer(
                    modifier = Modifier.height(
                        SettingsSpacing.rowGap
                    )
                )

                DeleteAccountRow(
                    isDeleting = isDeletingAccount,
                    onClick = { showDeleteConfirmation = true }
                )
            }
        }
    }

    if (canShowDeleteAccount && showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingAccount) {
                    showDeleteConfirmation = false
                }
            },
            title = {
                Text("Delete account?")
            },
            text = {
                Text(
                    "This permanently deletes your account, your game " +
                            "history, and your stats — on this device and " +
                            "from our servers. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteAccount()
                    },
                    enabled = !isDeletingAccount
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmation = false },
                    enabled = !isDeletingAccount
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DeleteAccountRow(
    isDeleting: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        enabled = !isDeleting,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.width(12.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (isDeleting) {
                        "Deleting account\u2026"
                    } else {
                        "Delete Account"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                Text(
                    text = "Permanently delete your account and all data",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                        .copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    // Neutral card in both states: the switch shows on/off. (It used to
    // take the teal "selected" styling when on, so a toggle looked like a
    // chosen theme option.) The whole row toggles.
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {

            // Icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(
                modifier = Modifier.width(12.dp)
            )

            // Text
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(
                modifier = Modifier.width(8.dp)
            )

            // Toggle
            // The row handles the toggle; the switch is the visual.
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor =
                        MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor =
                        MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor =
                        MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor =
                        MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    }
}

@Composable
private fun SettingActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(
                modifier = Modifier.width(12.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingInfoRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    // Plain row, no card: this is information, not an action, and the card
    // styling made it look tappable.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {

            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(
                modifier = Modifier.width(12.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Reads the versionName from the currently installed application package.
 *
 * This means the value comes from the APK installed on the device rather
 * than being hardcoded in the Settings screen.
 */
private fun getInstalledAppVersion(context: Context): String {
    return try {
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName
            ?.let { "Version $it" }
            ?: "Version unknown"
    } catch (_: PackageManager.NameNotFoundException) {
        "Version unknown"
    }
}

@MinesPreviews
@Composable
private fun SettingsScreenPreview() {
    MinesTheme {
        SettingsScreen(
            soundEnabled = true,
            hapticsEnabled = false,
            themePreference = ThemePreference.SYSTEM,
            isSignedIn = true,
            userName = "Jordan",
            onSoundToggle = {},
            onHapticsToggle = {},
            onThemePreferenceChange = {},
            onFeedbackClick = {},
            onSignOut = {},
            onSignInClick = {},
            onDeleteAccount = {},
            onHowToPlayClick = {},
            onBack = {}
        )
    }
}