package com.creationers.noorprayer.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.domain.PrayerBackupCodec
import com.creationers.noorprayer.ui.theme.NoorTheme

/**
 * Shown ONLY in the one-time legacy exporter build (`com.aistudio.noorprayer.kxmzqp`) when
 * `BuildConfig.SHOW_LEGACY_MIGRATION_BANNER` is enabled so existing users can export their JSON
 * backup in one tap before installing the new `com.creationers.noorprayer` build.
 */
@Composable
fun LegacyMigrationBanner(
    isBackupBusy: Boolean,
    onExportBackupUri: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onBannerMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorTheme.colors
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackupUri(uri)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .testTag("legacy_migration_banner"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.accentGold.copy(alpha = 0.65f)),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = NoorIcons.SystemUpdate,
                contentDescription = null,
                tint = colors.accentGold,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "New Noor Prayer v2.0 is ready",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Export a JSON backup to carry your streaks & schedules.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
            Button(
                onClick = {
                    runCatching {
                        exportLauncher.launch(PrayerBackupCodec.defaultBackupFileName())
                    }.onFailure {
                        onBannerMessage("Could not open system file picker for backup export.")
                    }
                },
                enabled = !isBackupBusy,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGold,
                    contentColor = colors.onAccentGold
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("legacy_migration_export_button")
            ) {
                Icon(
                    imageVector = NoorIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                AutoSizeSingleLineText(
                    text = "Export",
                    style = MaterialTheme.typography.labelMedium,
                    maxFontSize = 12.sp,
                    minFontSize = 10.sp,
                    color = colors.onAccentGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("legacy_migration_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss migration notice",
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
