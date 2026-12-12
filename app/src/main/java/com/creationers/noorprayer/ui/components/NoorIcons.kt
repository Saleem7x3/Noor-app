package com.creationers.noorprayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.creationers.noorprayer.R

/**
 * Lightweight local vector icon accessors replacing `material-icons-extended`
 * so the app ships only the exact glyphs it uses.
 */
object NoorIcons {
    val AutoGraph: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_auto_graph)

    val BrightnessAuto: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_brightness_auto)

    val DarkMode: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_dark_mode)

    val Download: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_download)

    val Fullscreen: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_fullscreen)

    val GpsFixed: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_gps_fixed)

    val GridView: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_grid_view)

    val Keyboard: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_keyboard)

    val LightMode: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_light_mode)

    val Mosque: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_mosque)

    val NotificationsActive: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_notifications_active)

    val NotificationsOff: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_notifications_off)

    val OpenInNew: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_open_in_new)

    val Remove: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_remove)

    val RestartAlt: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_restart_alt)

    val Schedule: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_schedule)

    val Snooze: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_snooze)

    val Stop: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_stop)

    val SystemUpdate: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_system_update)

    val Tune: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_tune)

    val Undo: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_noor_undo)
}
