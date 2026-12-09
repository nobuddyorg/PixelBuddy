package io.github.nobuddyorg.pixelbuddy.feature.home

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Where home's route tests run their stores and repositories (#248): settings, most used apps, the week in skies, the
 * pet's finds, the app list and the weather. Unconfined, so their work happens on the thread that asks for it, which
 * Compose's idle sync covers, instead of on IO or Default threads the tests would have to poll for. A store's file is
 * still written and read back as in the app.
 */
internal val TestIo: CoroutineDispatcher = Dispatchers.Unconfined
