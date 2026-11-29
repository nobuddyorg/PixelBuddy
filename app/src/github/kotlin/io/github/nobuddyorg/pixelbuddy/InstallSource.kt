package io.github.nobuddyorg.pixelbuddy

/**
 * The GitHub build is installed from an APK, not by a store: from Android 13 on, Android restricts its notification
 * access at first (#100).
 */
internal fun installedFromStore(): Boolean = false
