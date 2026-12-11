package io.github.nobuddyorg.pixelbuddy.core.testing

import android.content.ComponentName
import android.os.Process
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp

// The phones the flow tests run on (#295): apps named as the settings files of released versions name them, and those
// files. Home's flows (feature/home) and the app's flows across screens (app) share them; each module adds
// core/data/src/test/resources/settings/released to its test resources.

/** The settings file exported from v1.15.0 on a phone (#249), anonymized; also a test resource of `:core:data`. */
const val RELEASED_FILE: String = "v1.15.0.json"

/**
 * The label of the app `com.example.appN`, as the released settings file names apps (#249): its first letter steps
 * through the alphabet by five, so 26 apps in a row start with every letter and the favorites aren't all under one.
 */
fun flowLabel(n: Int): String = "${'A' + (n * 5) % 26} App $n"

/** The app [key], labelled by its number ([flowLabel]); in the work profile unless its user serial is 0. */
fun flowApp(key: AppKey): LauncherApp {
    val n = key.packageName.substringAfterLast("app").toInt()
    return LauncherApp(
        key = key,
        label = flowLabel(n),
        component = ComponentName(key.packageName, key.activityName),
        user = Process.myUserHandle(),
        isMainProfile = key.userSerial == 0L,
    )
}

/** `com.example.appN` in the main profile, as the anonymized settings file names it. */
fun flowKey(n: Int): AppKey = AppKey("com.example.app$n", "com.example.app$n.Main", 0L)

/** Apps 1 to [count], all in the main profile. */
fun flowApps(count: Int): List<LauncherApp> = (1..count).map { flowApp(flowKey(it)) }

/** The text of [name], a file from `settings/released` on the test classpath. */
fun releasedText(name: String = RELEASED_FILE): String =
    checkNotNull(FlowAppsAnchor::class.java.classLoader?.getResource(name)) { "$name not on the classpath" }.readText()

/** Every app the released file [name] names, in any profile: the phone had them all. */
fun releasedApps(name: String = RELEASED_FILE): List<LauncherApp> =
    Regex(""""packageName"\s*:\s*"([^"]+)"\s*,\s*"activityName"\s*:\s*"([^"]+)"\s*,\s*"userSerial"\s*:\s*(\d+)""")
        .findAll(releasedText(name))
        .map { AppKey(it.groupValues[1], it.groupValues[2], it.groupValues[3].toLong()) }
        .distinct()
        .map(::flowApp)
        .toList()

/** A class of this file, for its class loader. */
private object FlowAppsAnchor
