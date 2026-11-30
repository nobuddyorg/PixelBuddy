package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.home.nextRequests
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/**
 * "► Make PixelBuddy your home app" under the date while it isn't: opened like an app from the phone's app list, or
 * after "Not now" in the setup. A tap asks with Android's dialog, or opens its settings for the home app
 * ([nextRequests]); back on home the line is gone once PixelBuddy is the home app. "Not now" hides it until home is
 * opened again ([resetKey]), in memory only: it comes back the next time, but asks only once each time. As the home app,
 * nothing shows.
 *
 * What the line does, or null while it doesn't show. Kept by [HomeRoute], not by the header: the header leaves while
 * the search covers home, and "Not now" and Android's answer would leave with it. The line then came back after a
 * search, a moment after home, and pushed the apps down.
 */
@Composable
internal fun rememberHomeAppOffer(
    access: HomeAppAccess,
    resetKey: Int,
): HomeAppOffer? {
    // Asked each time home shows, e.g. back from Android's settings, where the home app may have changed. Unknown,
    // and so not shown, until then: home's first frame doesn't wait for Android's answer.
    var isDefault by remember(access) { mutableStateOf<Boolean?>(null) }
    // The dialog came back without the role: the next tap opens the settings.
    var refused by remember(access) { mutableStateOf(false) }
    val notNow = rememberSaveable(resetKey) { mutableStateOf(false) }
    LifecycleResumeEffect(access) {
        isDefault = access.isDefault()
        onPauseOrDispose {}
    }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            isDefault = access.isDefault()
            refused = isDefault == false
        }
    if (isDefault != false || notNow.value) return null
    return remember(access, refused, request, notNow) {
        HomeAppOffer(
            onMake = { request.launchFirst(access.nextRequests(refused)) },
            onNotNow = { notNow.value = true },
        )
    }
}

/** What the taps on [HomeAppHintLine] do, from [rememberHomeAppOffer]. */
@Immutable
internal class HomeAppOffer(
    val onMake: () -> Unit,
    val onNotNow: () -> Unit,
)

/** Starts the first of [intents] that something can open; nothing if none can. */
private fun ActivityResultLauncher<Intent>.launchFirst(intents: List<Intent>) {
    for (intent in intents) {
        try {
            launch(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // This phone hasn't got that screen: try the next one.
        } catch (_: SecurityException) {
            // Guarded by a permission: try the next one.
        }
    }
}

/**
 * The line of [rememberHomeAppOffer]: the offer in the accent colour like the access hints (#100), and a quieter "Not now" after
 * it, lined up like the clock. On a narrow screen or with large text the offer wraps; "Not now" stays in sight.
 */
@Composable
internal fun HomeAppHintLine(
    onMake: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    align: Alignment.Horizontal = Alignment.Start,
) {
    val (arrangement, textAlign) =
        when (align) {
            Alignment.CenterHorizontally -> Arrangement.Center to TextAlign.Center
            Alignment.End -> Arrangement.End to TextAlign.End
            else -> Arrangement.Start to TextAlign.Start
        }
    Row(
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onMake),
        ) {
            BasicText(
                "► " + stringResource(R.string.home_make_home_app),
                style = PixelText.small.copy(color = PixelBuddyTheme.style.accent, textAlign = textAlign),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onNotNow)
                    .padding(start = 16.dp),
        ) {
            BasicText(stringResource(R.string.home_make_home_app_not_now), style = PixelText.small, maxLines = 1)
        }
    }
}
