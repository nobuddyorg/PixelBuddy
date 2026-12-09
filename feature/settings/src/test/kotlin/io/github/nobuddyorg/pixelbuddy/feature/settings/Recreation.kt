package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.ext.junit.rules.ActivityScenarioRule

/** The answer an activity started for a result gives, for the request with [requestCode]. */
internal class WaitingResult(
    val requestCode: Int,
    val data: Intent,
    val resultCode: Int = Activity.RESULT_OK,
)

/**
 * Recreates what [restoration] shows, as a rotation or a dark-mode switch does, and hands a [result] that came back
 * meanwhile to the new composition: its launchers, registered again under their saved keys, get it as Android gives it
 * after a recreation (#234).
 */
internal fun AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>.recreate(
    restoration: StateRestorationTester,
    result: WaitingResult? = null,
) {
    restoration.emulateSavedInstanceStateRestore()
    result?.let {
        runOnUiThread {
            activity.activityResultRegistry.dispatchResult(
                it.requestCode,
                it.resultCode,
                it.data,
            )
        }
    }
    waitForIdle()
}
