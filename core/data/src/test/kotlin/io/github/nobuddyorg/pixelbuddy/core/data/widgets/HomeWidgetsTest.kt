package io.github.nobuddyorg.pixelbuddy.core.data.widgets

import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.os.DeadObjectException
import android.os.Process
import android.os.TransactionTooLargeException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowContextImpl
import org.robolectric.util.ReflectionHelpers
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class HomeWidgetsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(app)
    private val widgets = HomeWidgets(app)
    private val density = app.resources.displayMetrics.density

    private fun provider(
        name: String,
        label: String,
        configure: ComponentName? = null,
        minHeightDp: Int = 100,
        resize: Int = AppWidgetProviderInfo.RESIZE_NONE,
        features: Int = 0,
    ): AppWidgetProviderInfo =
        AppWidgetProviderInfo().apply {
            provider = ComponentName("org.example.$name", "org.example.$name.Widget")
            this.configure = configure
            minHeight = (minHeightDp * density).toInt()
            minResizeHeight = (60 * density).toInt()
            maxResizeHeight = (300 * density).toInt()
            resizeMode = resize
            widgetFeatures = features
            // The label and profile come from the hidden provider info, as on a phone.
            ReflectionHelpers.setField(
                this,
                "providerInfo",
                ActivityInfo().apply {
                    packageName = "org.example.$name"
                    this.name = "org.example.$name.Widget"
                    nonLocalizedLabel = label
                    applicationInfo =
                        ApplicationInfo().apply {
                            packageName = "org.example.$name"
                            uid = Process.myUid()
                        }
                },
            )
        }

    @Test
    fun `providers are listed by app and name`() {
        shadowOf(manager).addInstalledProvidersForProfile(Process.myUserHandle(), provider("notes", "Notes"))
        shadowOf(manager).addInstalledProvidersForProfile(Process.myUserHandle(), provider("clock", "World clock"))

        assertEquals(listOf("World clock", "Notes"), widgets.providers().map { it.label })
    }

    @Test
    fun `a widget binds right away when PixelBuddy may`() {
        val info = provider("clock", "Clock")
        shadowOf(manager).addInstalledProvidersForProfile(Process.myUserHandle(), info)
        shadowOf(manager).setAllowedToBindAppWidgets(true)

        val binding = widgets.add(widgets.providers().single())

        assertIs<WidgetBinding.Bound>(binding)
    }

    @Test
    fun `otherwise the user is asked to allow it`() {
        shadowOf(manager).addInstalledProvidersForProfile(Process.myUserHandle(), provider("clock", "Clock"))
        shadowOf(manager).setAllowedToBindAppWidgets(false)

        val binding = assertIs<WidgetBinding.NeedsPermission>(widgets.add(widgets.providers().single()))

        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, binding.intent.action)
        assertEquals(binding.id, binding.intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        assertEquals(
            ComponentName("org.example.clock", "org.example.clock.Widget"),
            binding.intent.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName::class.java),
        )
        assertEquals(
            Process.myUserHandle(),
            binding.intent.getParcelableExtra(
                AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,
                android.os.UserHandle::class.java,
            ),
        )
    }

    @Test
    fun `a widget with a setup screen is set up first, unless it is optional and can be done later (#269)`() {
        val setup = ComponentName("org.example.notes", "org.example.notes.Setup")
        val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL
        val later = AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        shadowOf(manager).addBoundWidget(1, provider("notes", "Notes", configure = setup))
        shadowOf(manager).addBoundWidget(2, provider("notes", "Notes", configure = setup, features = optional))
        shadowOf(manager).addBoundWidget(3, provider("clock", "Clock"))
        shadowOf(manager).addBoundWidget(4, provider("notes", "Notes", configure = setup, features = optional or later))

        val intent = assertNotNull(widgets.configureIntent(1))
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE, intent.action)
        assertEquals(setup, intent.component)
        assertEquals(1, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        // Optional alone: there would be no other way to its setup.
        assertNotNull(widgets.configureIntent(2))
        assertNull(widgets.configureIntent(3))
        assertNull(widgets.configureIntent(4))
    }

    @Test
    fun `only a widget that says so can be set up again (#269)`() {
        val setup = ComponentName("org.example.notes", "org.example.notes.Setup")
        val later = AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        shadowOf(manager).addBoundWidget(1, provider("notes", "Notes", configure = setup, features = later))
        shadowOf(manager).addBoundWidget(2, provider("notes", "Notes", configure = setup))
        shadowOf(manager).addBoundWidget(3, provider("clock", "Clock", features = later))

        assertTrue(widgets.canSetUpAgain(1))
        assertEquals(setup, widgets.setupAgainIntent(1)?.component)
        assertFalse(widgets.canSetUpAgain(2))
        assertFalse(widgets.canSetUpAgain(3))
        assertFalse(widgets.canSetUpAgain(99))
    }

    @Test
    fun `heights come from the widget, resizable ones within their limits`() {
        shadowOf(manager).addBoundWidget(1, provider("clock", "Clock", minHeightDp = 100))
        shadowOf(
            manager,
        ).addBoundWidget(
            2,
            provider("notes", "Notes", minHeightDp = 100, resize = AppWidgetProviderInfo.RESIZE_VERTICAL),
        )

        assertEquals(WidgetHeights(100, 100, 100), widgets.heights(1))
        val resizable = assertNotNull(widgets.heights(2))
        assertEquals(100, resizable.default)
        assertEquals(60, resizable.min)
        assertEquals(300, resizable.max)
        assertTrue(resizable.resizable)
    }

    @Test
    fun `a chosen height stays within what the widget may have, whatever a file says`() {
        val heights = WidgetHeights(default = 100, min = 60, max = 300)

        assertEquals(100, heights.of(null))
        assertEquals(200, heights.of(200))
        assertEquals(60, heights.of(-5))
        assertEquals(300, heights.of(1_000_000))
        // A widget taller than any may be made keeps its own height until one is chosen.
        assertEquals(600, WidgetHeights(default = 600, min = 60, max = 480).of(null))
    }

    @Test
    fun `a widget whose app is gone has no name, height or view`() {
        assertNull(widgets.label(99))
        assertNull(widgets.heights(99))
        assertNull(widgets.createView(app, 99))
    }

    @Test
    fun `the slot shows the widget's name and view`() {
        shadowOf(manager).addBoundWidget(1, provider("clock", "Clock"))

        assertEquals("Clock", widgets.label(1))
        assertNotNull(widgets.createView(app, 1))
        widgets.startListening()
        widgets.stopListening()
        widgets.remove(1)
    }

    private val listening get() = shadowOf(ReflectionHelpers.getField<AppWidgetHost>(widgets, "host")).isListening

    @Test
    fun `widgets update while one home or the other is visible`() {
        // Home opened from the app list, then the Home button's: Android starts the second before it stops the first.
        widgets.startListening()
        widgets.startListening()
        widgets.stopListening()
        assertTrue(listening)

        widgets.stopListening()
        assertFalse(listening)
    }

    @Test
    fun `a stop too many doesn't keep the next start from listening`() {
        widgets.stopListening()
        widgets.startListening()

        assertTrue(listening)
    }

    /** A host whose calls fail with [failure] while it is set, like a binder call that failed. */
    private class FailingHost(
        context: Context,
    ) : AppWidgetHost(context, HomeWidgets.HOST_ID) {
        var failure: RuntimeException? = null
        val calls = mutableListOf<String>()

        override fun startListening() {
            calls += "start"
            failure?.let { throw it }
        }

        override fun stopListening() {
            calls += "stop"
        }
    }

    @Test
    fun `a widget update too large for one call or a dead service doesn't end home, other failures do (#230)`() {
        val host = FailingHost(app)
        val failing =
            HomeWidgets(app, manager, { host }) { context, id, info ->
                host.failure?.let { throw it }
                createView(context, id, info)
            }
        shadowOf(manager).addBoundWidget(1, provider("clock", "Clock"))

        host.failure = RuntimeException("system server dead?", TransactionTooLargeException())
        failing.startListening()
        assertNull(failing.createView(app, 1))
        failing.stopListening()
        host.failure = RuntimeException("system server dead?", DeadObjectException())
        failing.startListening()
        failing.stopListening()
        host.failure = null
        failing.startListening()
        assertNotNull(failing.createView(app, 1))
        failing.stopListening()
        assertEquals(listOf("start", "stop", "start", "stop", "start", "stop"), host.calls)

        host.failure = IllegalStateException("a bug")
        assertFailsWith<IllegalStateException> { failing.startListening() }
        assertFailsWith<IllegalStateException> { failing.createView(app, 1) }
    }

    @Test
    fun `without the widget service there is no widget slot (#230)`() {
        assertNotNull(HomeWidgets.of(app))

        Shadow.extract<ShadowContextImpl>(app.baseContext).removeSystemService(Context.APPWIDGET_SERVICE)

        assertNull(HomeWidgets.of(app))
    }
}
