package io.github.nobuddyorg.pixelbuddy

import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock

/**
 * Play build: no gesture locks the screen. Only an accessibility service can, and Google Play wants a declaration with a
 * video for one (#75).
 */
internal fun flavorScreenLock(): ScreenLock? = null
