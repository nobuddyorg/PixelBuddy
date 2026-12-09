package io.github.nobuddyorg.pixelbuddy.core.testing

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/** A lifecycle a test moves by hand through [registry]; it starts [initial], RESUMED unless a test needs otherwise. */
class TestLifecycle(
    initial: Lifecycle.State = Lifecycle.State.RESUMED,
) : LifecycleOwner {
    val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = initial }
    override val lifecycle: Lifecycle get() = registry
}
