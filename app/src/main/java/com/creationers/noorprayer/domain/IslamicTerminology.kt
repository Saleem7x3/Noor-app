package com.creationers.noorprayer.domain

import androidx.compose.runtime.Immutable
import java.util.Locale
import java.util.TimeZone

/**
 * Controls regional Islamic terminology spelling across the app and notifications.
 * - [AUTO]: Uses South Asian spelling (Azan, Jamaat, Zuhr, Jummah, Azkar) for Pakistan, India,
 *   and Bangladesh timezones/cities, and International spelling elsewhere.
 * - [INTERNATIONAL]: Forces Adhan, Jama'ah, Dhuhr, Jumu'ah, Athkaar.
 * - [SOUTH_ASIAN]: Forces Azan, Jamaat, Zuhr, Jummah, Azkar.
 */
enum class TerminologyMode(val displayName: String) {
    AUTO("Auto"),
    INTERNATIONAL("International"),
    SOUTH_ASIAN("South Asian");

    companion object {
        fun fromStoredName(raw: String?): TerminologyMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Immutable regional Islamic vocabulary set used across screens, dialogs, and notifications.
 */
@Immutable
data class IslamicTerms(
    val adhan: String = "Adhan",
    val jamaah: String = "Jama'ah",
    val dhuhr: String = "Dhuhr",
    val jumuah: String = "Jumu'ah",
    val athkaar: String = "Athkaar",
    val isSouthAsian: Boolean = false
) {
    val adhanUpper: String get() = adhan.uppercase(Locale.US)
    val jamaahUpper: String get() = jamaah.uppercase(Locale.US)
    val dhuhrUpper: String get() = dhuhr.uppercase(Locale.US)
    val jumuahUpper: String get() = jumuah.uppercase(Locale.US)
    val athkaarUpper: String get() = athkaar.uppercase(Locale.US)

    fun congregationLabel(isJumuah: Boolean): String = if (isJumuah) jumuah else jamaah

    fun congregationUpper(isJumuah: Boolean): String = congregationLabel(isJumuah).uppercase(Locale.US)

    fun prayerDisplayName(prayerId: String, isFriday: Boolean = false): String =
        when (prayerId.uppercase(Locale.US)) {
            "FAJR" -> "Fajr"
            "DHUHR" -> if (isFriday) jumuah else dhuhr
            "JUMUAH" -> jumuah
            "ASR" -> "Asr"
            "MAGHRIB" -> "Maghrib"
            "ISHA" -> "Isha"
            else -> prayerId
        }

    fun slotDisplayName(slot: PrayerIconSlot): String = when (slot) {
        PrayerIconSlot.FAJR -> "Fajr"
        PrayerIconSlot.DHUHR -> dhuhr
        PrayerIconSlot.ASR -> "Asr"
        PrayerIconSlot.MAGHRIB -> "Maghrib"
        PrayerIconSlot.ISHA -> "Isha"
        PrayerIconSlot.DEFAULT -> "Neutral"
    }

    companion object {
        val International = IslamicTerms(
            adhan = "Adhan",
            jamaah = "Jama'ah",
            dhuhr = "Dhuhr",
            jumuah = "Jumu'ah",
            athkaar = "Athkaar",
            isSouthAsian = false
        )

        val SouthAsian = IslamicTerms(
            adhan = "Azan",
            jamaah = "Jamaat",
            dhuhr = "Zuhr",
            jumuah = "Jummah",
            athkaar = "Azkar",
            isSouthAsian = true
        )
    }
}

object IslamicTerminologyResolver {

    private val SOUTH_ASIAN_TIMEZONE_IDS = setOf(
        "asia/karachi",
        "asia/kolkata",
        "asia/calcutta",
        "asia/dhaka",
        "asia/dacca"
    )

    private val SOUTH_ASIAN_COUNTRY_TOKENS = listOf(
        "pakistan",
        "india",
        "bangladesh"
    )

    fun isSouthAsianTimeZoneId(timeZoneId: String?): Boolean {
        if (timeZoneId.isNullOrBlank()) return false
        return timeZoneId.trim().lowercase(Locale.US) in SOUTH_ASIAN_TIMEZONE_IDS
    }

    fun isSouthAsianContext(
        city: CityLocation?,
        deviceTimeZoneId: String = TimeZone.getDefault().id
    ): Boolean {
        if (city != null) {
            val countryLower = city.country.lowercase(Locale.US)
            if (SOUTH_ASIAN_COUNTRY_TOKENS.any { countryLower.contains(it) }) {
                return true
            }
            val cityTzId = PrayerTimeCalculator.getTimeZoneForCity(city).id
            if (isSouthAsianTimeZoneId(cityTzId)) {
                return true
            }
            // India Standard Time (UTC+5:30) is geographically South Asian even for custom/GPS coordinates
            if (kotlin.math.abs(city.timeZoneOffsetHours - 5.5) < 0.05) {
                return true
            }
            // For custom/GPS locations in UTC+5 or UTC+6, also respect device timezone if set to PK/BD
            val isDynamicCity = city.id.startsWith("gps_", ignoreCase = true) ||
                city.id.startsWith("custom_", ignoreCase = true)
            if (isDynamicCity &&
                (kotlin.math.abs(city.timeZoneOffsetHours - 5.0) < 0.05 ||
                    kotlin.math.abs(city.timeZoneOffsetHours - 6.0) < 0.05) &&
                isSouthAsianTimeZoneId(deviceTimeZoneId)
            ) {
                return true
            }
            // If user explicitly chose a non-South-Asian city (e.g. Makkah, London), follow the city unless device TZ matches only when no city
            return false
        }
        return isSouthAsianTimeZoneId(deviceTimeZoneId)
    }

    fun resolve(
        mode: TerminologyMode,
        city: CityLocation?,
        deviceTimeZoneId: String = TimeZone.getDefault().id
    ): IslamicTerms = when (mode) {
        TerminologyMode.SOUTH_ASIAN -> IslamicTerms.SouthAsian
        TerminologyMode.INTERNATIONAL -> IslamicTerms.International
        TerminologyMode.AUTO -> if (isSouthAsianContext(city, deviceTimeZoneId)) {
            IslamicTerms.SouthAsian
        } else {
            IslamicTerms.International
        }
    }
}
