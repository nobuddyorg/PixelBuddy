package io.github.nobuddyorg.pixelbuddy.feature.home

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch

/** A page of the phone's settings the search finds by its [label] or one of its comma-separated [keywords]. */
internal data class SystemPage(
    val action: String,
    @param:StringRes val label: Int,
    @param:StringRes val keywords: Int,
    val minSdk: Int = Build.VERSION_CODES.Q,
)

/**
 * The settings pages the search knows (#69); some phones lack some, so opening one must be guarded. Pages newer than
 * the phone (their [SystemPage.minSdk]) are left out where they are used, so their constants may be newer too.
 */
@SuppressLint("InlinedApi")
internal val SystemPages: List<SystemPage> =
    listOf(
        SystemPage(Settings.ACTION_WIFI_SETTINGS, R.string.page_wifi, R.string.page_wifi_keywords),
        SystemPage(Settings.ACTION_BLUETOOTH_SETTINGS, R.string.page_bluetooth, R.string.page_bluetooth_keywords),
        SystemPage(Settings.ACTION_NETWORK_OPERATOR_SETTINGS, R.string.page_mobile, R.string.page_mobile_keywords),
        SystemPage(Settings.ACTION_AIRPLANE_MODE_SETTINGS, R.string.page_airplane, R.string.page_airplane_keywords),
        SystemPage(Settings.ACTION_DATA_USAGE_SETTINGS, R.string.page_data_usage, R.string.page_data_usage_keywords),
        SystemPage(Settings.ACTION_VPN_SETTINGS, R.string.page_vpn, R.string.page_vpn_keywords),
        SystemPage(Settings.ACTION_DISPLAY_SETTINGS, R.string.page_display, R.string.page_display_keywords),
        SystemPage(
            Settings.ACTION_NIGHT_DISPLAY_SETTINGS,
            R.string.page_night_light,
            R.string.page_night_light_keywords,
        ),
        SystemPage(Settings.ACTION_SOUND_SETTINGS, R.string.page_sound, R.string.page_sound_keywords),
        SystemPage(Intent.ACTION_POWER_USAGE_SUMMARY, R.string.page_battery, R.string.page_battery_keywords),
        SystemPage(
            Settings.ACTION_BATTERY_SAVER_SETTINGS,
            R.string.page_battery_saver,
            R.string.page_battery_saver_keywords,
        ),
        SystemPage(
            Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS,
            R.string.page_notifications,
            R.string.page_notifications_keywords,
            minSdk = Build.VERSION_CODES.TIRAMISU,
        ),
        SystemPage(Settings.ACTION_APPLICATION_SETTINGS, R.string.page_apps, R.string.page_apps_keywords),
        SystemPage(
            Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
            R.string.page_default_apps,
            R.string.page_default_apps_keywords,
        ),
        SystemPage(Settings.ACTION_LOCATION_SOURCE_SETTINGS, R.string.page_location, R.string.page_location_keywords),
        SystemPage(Settings.ACTION_SECURITY_SETTINGS, R.string.page_security, R.string.page_security_keywords),
        SystemPage(Settings.ACTION_PRIVACY_SETTINGS, R.string.page_privacy, R.string.page_privacy_keywords),
        SystemPage(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.string.page_storage, R.string.page_storage_keywords),
        SystemPage(
            Settings.ACTION_ACCESSIBILITY_SETTINGS,
            R.string.page_accessibility,
            R.string.page_accessibility_keywords,
        ),
        SystemPage(Settings.ACTION_LOCALE_SETTINGS, R.string.page_language, R.string.page_language_keywords),
        SystemPage(Settings.ACTION_DATE_SETTINGS, R.string.page_date, R.string.page_date_keywords),
        SystemPage(Settings.ACTION_NFC_SETTINGS, R.string.page_nfc, R.string.page_nfc_keywords),
        SystemPage(Settings.ACTION_DEVICE_INFO_SETTINGS, R.string.page_about, R.string.page_about_keywords),
        SystemPage(
            Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            R.string.page_developer,
            R.string.page_developer_keywords,
        ),
    )

/**
 * [items] matching [query] by their [label] or one of their [aliases], best first, each once; the ranges highlight
 * the label when it matched (not an alias).
 */
internal fun <T> searchWithAliases(
    items: List<T>,
    query: String,
    label: (T) -> String,
    aliases: (T) -> List<String>,
): List<Pair<T, List<IntRange>>> {
    val candidates =
        items.flatMap { item ->
            listOf(Triple(item, label(item), true)) + aliases(item).map { Triple(item, it, false) }
        }
    return AppSearch
        .search(candidates, query) { it.second }
        .distinctBy { it.item.first }
        .map { result -> result.item.first to if (result.item.third) result.match.ranges else emptyList() }
}

/** The comma-separated keywords of a page, trimmed, without empty ones. */
internal fun keywordList(keywords: String): List<String> =
    keywords.split(',').map { it.trim() }.filter { it.isNotEmpty() }
