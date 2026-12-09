package io.github.nobuddyorg.pixelbuddy.core.testing

import android.content.ComponentName
import android.os.Process
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp

/** The Robolectric qualifiers of a Galaxy S24, the phone the screenshots are drawn for. */
const val S24 = "w411dp-h891dp-420dpi"

/**
 * An app as the launcher lists it, named [label]; its package is "pkg." and the label's letters and digits in lower
 * case. A [work] app is in the work profile (user serial 10).
 */
fun launcherApp(
    label: String,
    work: Boolean = false,
    pkg: String = "pkg." + label.filter(Char::isLetterOrDigit).lowercase().ifEmpty { "x" },
): LauncherApp =
    LauncherApp(
        key = AppKey(pkg, "$pkg.Main", if (work) 10 else 0),
        label = label,
        component = ComponentName(pkg, "$pkg.Main"),
        user = Process.myUserHandle(),
        isMainProfile = !work,
    )
