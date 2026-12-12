package com.creationers.noorprayer.ui.feature.alerts

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creationers.noorprayer.ui.components.AutoSizeSingleLineText
import com.creationers.noorprayer.ui.components.NoorIcons
import com.creationers.noorprayer.ui.components.appleSpringClickable
import com.creationers.noorprayer.ui.theme.NoorTheme
import com.creationers.noorprayer.ui.theme.asMonoPrecision

@Composable
internal fun TestNotificationPanel(
    shouldShowNotification: Boolean,
    eventTitle: String,
    hiddenReason: String?,
    accentForEvent: Color,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSendTestNotification: () -> Unit,
    onPostLiveEventNotification: () -> Unit
) {
    val colors = NoorTheme.colors

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .appleSpringClickable(shape = RoundedCornerShape(8.dp)) {
                    onToggleExpanded()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("trigger_system_notification_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (shouldShowNotification) accentForEvent else colors.inkTertiary)
            )
            AutoSizeSingleLineText(
                text = if (shouldShowNotification) {
                    "Live Alert · $eventTitle"
                } else {
                    "Alert Paused · ${hiddenReason ?: eventTitle}"
                },
                style = MaterialTheme.typography.labelSmall.asMonoPrecision(),
                maxFontSize = 10.5.sp,
                minFontSize = 8.5.sp,
                color = colors.inkSecondary
            )
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Expand alert test actions",
                tint = colors.inkTertiary,
                modifier = Modifier.size(14.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onSendTestNotification,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, colors.hairlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.inkPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("send_test_notification_button")
                ) {
                    Icon(
                        imageVector = NoorIcons.NotificationsActive,
                        contentDescription = null,
                        tint = colors.accentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoSizeSingleLineText(
                        text = "Send Test",
                        style = MaterialTheme.typography.labelLarge,
                        maxFontSize = 12.sp,
                        minFontSize = 9.5.sp,
                        color = colors.inkPrimary
                    )
                }

                OutlinedButton(
                    onClick = onPostLiveEventNotification,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, colors.accentGold.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentGold),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("post_live_notification_button")
                ) {
                    AutoSizeSingleLineText(
                        text = "Post Live Alert",
                        style = MaterialTheme.typography.labelLarge,
                        maxFontSize = 12.sp,
                        minFontSize = 9.5.sp,
                        color = colors.accentGold
                    )
                }
            }
        }
    }
}
