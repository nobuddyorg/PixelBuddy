package io.github.nobuddyorg.pixelbuddy

import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock

/** GitHub build: a gesture can lock the screen, through the opt-in lock service (#16). */
internal fun flavorScreenLock(): ScreenLock? = LockService
