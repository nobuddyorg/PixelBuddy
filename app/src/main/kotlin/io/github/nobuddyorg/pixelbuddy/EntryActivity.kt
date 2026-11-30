package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * PixelBuddy in the phone's app list, also what Google Play's and the installer's "Open" start. It has no screen of its
 * own and is gone at once. While PixelBuddy isn't the home app, it opens home like an app: the setup the first time,
 * and then home with the offer to become the home app. While it is, the user is home already and this is PixelBuddy's
 * own row in its own list, so it opens the settings, like other launchers do. [MainActivity] stays the home screen
 * the Home button opens, unchanged.
 *
 * Home opened like this stays out of Recents, like the home screen it is about to become: the app list brings it back
 * as it was. So this one takes its own task with it, or Recents would keep an empty "PixelBuddy" that only leads here
 * again. The settings start in that task and are in Recents like any app's.
 */
class EntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val destination = destination(this)
        startActivity(destination)
        // Home starts in a task of its own and would leave this one empty; the settings start in this one.
        if (destination.component?.className == SettingsActivity::class.java.name) finish() else finishAndRemoveTask()
    }

    companion object {
        /** Where the app list leads: the settings while PixelBuddy is the home app, else home. */
        internal fun destination(context: Context): Intent {
            val isHome = HomeRole.nextAction(context) == HomeRoleAction.None
            return Intent(context, if (isHome) SettingsActivity::class.java else MainActivity::class.java)
        }
    }
}
