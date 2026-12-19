package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppFont
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSharing
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Corners
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ShareItem
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SymbolStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.startFirstAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

// Sharing a cartridge with someone else (#336): the list of what goes along, the share sheet, and on the other phone
// the preview of a cartridge file before it is added.

internal val ShareItem.title: Int
    get() =
        when (this) {
            ShareItem.Look -> R.string.share_item_look
            ShareItem.Icons -> R.string.share_item_icons
            ShareItem.Gestures -> R.string.share_item_gestures
            ShareItem.World -> R.string.share_item_world
            ShareItem.Pet -> R.string.share_item_pet
            ShareItem.Home -> R.string.share_item_home
            ShareItem.Favorites -> R.string.share_item_favorites
            ShareItem.Hidden -> R.string.share_item_hidden
            ShareItem.Groups -> R.string.share_item_groups
            ShareItem.Focus -> R.string.share_item_focus
            ShareItem.Limits -> R.string.share_item_limits
            ShareItem.Pictures -> R.string.share_item_pictures
        }

private val ShareItem.summary: Int
    get() =
        when (this) {
            ShareItem.Look -> R.string.share_item_look_summary
            ShareItem.Icons -> R.string.share_item_icons_summary
            ShareItem.Gestures -> R.string.share_item_gestures_summary
            ShareItem.World -> R.string.share_item_world_summary
            ShareItem.Pet -> R.string.share_item_pet_summary
            ShareItem.Home -> R.string.share_item_home_summary
            ShareItem.Favorites -> R.string.share_item_favorites_summary
            ShareItem.Hidden -> R.string.share_item_hidden_summary
            ShareItem.Groups -> R.string.share_item_groups_summary
            ShareItem.Focus -> R.string.share_item_focus_summary
            ShareItem.Limits -> R.string.share_item_limits_summary
            ShareItem.Pictures -> R.string.share_item_pictures_summary
        }

/** The list before sharing a cartridge (#336): what is ticked, and whether the last share failed. */
@Immutable
data class CartridgeShareUi(
    val items: Set<ShareItem>,
    val failed: Boolean = false,
)

/**
 * Which cartridge is about to be shared (#336) and what of it is ticked: at first all that it has but the personal
 * parts ([CartridgeSharing.defaults]). Kept across a recreation; that the last share failed isn't.
 */
@Stable
internal class CartridgeShareChoice(
    cartridgeId: String? = null,
    items: Set<ShareItem> = emptySet(),
) {
    var cartridgeId by mutableStateOf(cartridgeId)
        private set
    var items by mutableStateOf(items)
        private set
    var failed by mutableStateOf(false)

    /** The list for the cartridge [id] of [settings], with the ticks it starts with. */
    fun start(
        settings: Settings,
        id: String,
    ) {
        val content = CartridgeArchive.shared(settings, setOf(id)).singleOrNull()?.content ?: return
        cartridgeId = id
        items = CartridgeSharing.defaults(content)
        failed = false
    }

    fun set(
        item: ShareItem,
        on: Boolean,
    ) {
        items = if (on) items + item else items - item
        failed = false
    }

    /** The list's state for the cartridge [id]; null for another one. */
    fun ui(id: String?): CartridgeShareUi? = CartridgeShareUi(items, failed).takeIf { id != null && id == cartridgeId }

    companion object {
        val saver: Saver<CartridgeShareChoice, ArrayList<String>> =
            Saver(
                save = { choice ->
                    arrayListOf(choice.cartridgeId.orEmpty()).apply { addAll(choice.items.map { it.name }) }
                },
                restore = { saved -> CartridgeShareChoice(saved[0].ifEmpty { null }, ShareItem.of(saved.drop(1))) },
            )
    }
}

/**
 * The page before sharing [cartridge] (#336): how it goes, and a box for each part it has, what changes the look and
 * the play first, then the personal ones, which stay out until ticked. Triggers aren't among them: they never go along.
 * "Share" opens the share sheet with what is ticked.
 */
@Composable
internal fun CartridgeSharePage(
    cartridge: Cartridge,
    settings: Settings,
    ui: CartridgeShareUi,
    onAction: (SettingsAction) -> Unit,
) {
    val content =
        remember(settings, cartridge.id) {
            CartridgeArchive.shared(settings, setOf(cartridge.id)).singleOrNull()?.content
        }
    val available = content?.let(CartridgeSharing::available).orEmpty()
    Column {
        BasicText(stringResource(R.string.cartridge_share_text, cartridge.label), style = BodyStyle)
        if (available.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            BasicText(stringResource(R.string.cartridge_share_nothing), style = MutedStyle)
        }
        val (personal, play) = available.partition { it.personal }
        if (play.isNotEmpty()) {
            SectionHeader(stringResource(R.string.cartridge_share_look))
            play.forEach { item -> ShareItemRow(item, item in ui.items, onAction) }
        }
        if (personal.isNotEmpty()) {
            SectionHeader(stringResource(R.string.cartridge_share_personal))
            BasicText(stringResource(R.string.cartridge_share_personal_text), style = MutedStyle)
            personal.forEach { item -> ShareItemRow(item, item in ui.items, onAction) }
        }
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.cartridge_share_note), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        TextButton(
            stringResource(R.string.cartridge_share_send),
            { onAction(SettingsAction.SendCartridge) },
            enabled = available.any { it in ui.items },
        )
        if (ui.failed) {
            BasicText(
                stringResource(R.string.cartridge_share_failed),
                style = BodyStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** One part a shared cartridge can bring (#336), ticked or not, with what it is. */
@Composable
private fun ShareItemRow(
    item: ShareItem,
    checked: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    val accent = PixelBuddyTheme.style.accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = { on -> onAction(SettingsAction.SetShareItem(item, on)) },
                ).padding(vertical = 8.dp),
    ) {
        // Shown only: TalkBack says the box's state itself.
        BasicText(
            if (checked) "[x]" else "[ ]",
            style = BodyStyle.copy(color = if (checked) accent else MutedTextColor),
            modifier = Modifier.clearAndSetSemantics {},
        )
        Column(Modifier.padding(start = 12.dp)) {
            BasicText(stringResource(item.title), style = BodyStyle)
            BasicText(stringResource(item.summary), style = MutedStyle)
        }
    }
}

/**
 * The cartridge file shown before it is added (#336), opened with PixelBuddy or picked with "Import cartridges".
 * Kept across a recreation as the file's address only: its contents, pictures and all, are read again from it then.
 */
@Stable
internal class CartridgePreview(
    private val shown: MutableState<String?>,
) {
    /** The file shown, or null for none. */
    val uri: Uri? get() = shown.value?.let(Uri::parse)

    /** What the file holds, once read; null meanwhile, and after a recreation until it is read again. */
    var archive by mutableStateOf<CartridgeArchive.Archive?>(null)
        private set

    fun show(
        uri: Uri,
        archive: CartridgeArchive.Archive,
    ) {
        shown.value = uri.toString()
        this.archive = archive
    }

    /** Nothing shown any more: added, cancelled or left. */
    fun close() {
        shown.value = null
        archive = null
    }
}

@Composable
internal fun rememberCartridgePreview(): CartridgePreview {
    val shown = rememberSaveable { mutableStateOf<String?>(null) }
    return remember { CartridgePreview(shown) }
}

/**
 * What the preview of a cartridge file shows (#336): each cartridge in it, whether they all fit, and the icons to
 * draw its mock-up with (none: plain squares).
 */
@Immutable
data class CartridgePreviewUi(
    val cartridges: List<PreviewedCartridge>,
    val fits: Boolean = true,
    val icons: IconRepository? = null,
)

/**
 * One cartridge of a file in its preview (#336): its [name], the one it is added as ([addedAs], another if there is
 * one of that name), the items it [brings], and the look, icon style and [apps] its mock-up shows: this phone's own
 * where it brings none.
 */
@Immutable
data class PreviewedCartridge(
    val name: String,
    val addedAs: String,
    val brings: List<ShareItem>,
    val appearance: Appearance,
    val iconStyle: IconStyleSetting,
    val apps: List<LauncherApp> = emptyList(),
)

/**
 * The preview of [archive] on this phone with [settings] (#336): the look and icons each cartridge would bring over
 * this phone's own, with its favorites this phone has ([installed], by package name), else this phone's [favorites].
 */
internal fun cartridgePreviewUi(
    archive: CartridgeArchive.Archive,
    settings: Settings,
    installed: List<LauncherApp>,
    favorites: List<LauncherApp>,
    icons: IconRepository?,
): CartridgePreviewUi {
    val names = settings.cartridges.cartridges.mapTo(ArrayList()) { it.label }
    val leftOut = archive.leftOut.orEmpty()
    val cartridges =
        archive.cartridges.map { shared ->
            val content = shared.content
            val theirs =
                content.apps
                    ?.favorites
                    ?.takeIf { ShareItem.Favorites !in leftOut }
                    ?.mapNotNull { key ->
                        installed.firstOrNull { it.key == key } ?: installed.firstOrNull {
                            it.key.packageName == key.packageName
                        }
                    }.orEmpty()
            PreviewedCartridge(
                name = shared.name,
                addedAs = CartridgeArchive.uniqueName(shared.name, names).also { names += it },
                brings = CartridgeSharing.brings(content, leftOut),
                appearance = content.look?.applyTo(settings.appearance) ?: settings.appearance,
                iconStyle = content.iconStyle ?: settings.iconStyle,
                apps = theirs.ifEmpty { favorites }.take(MOCKUP_APPS),
            )
        }
    return CartridgePreviewUi(cartridges, CartridgeArchive.fits(settings, cartridges.size), icons)
}

/**
 * The preview page of a cartridge file (#336): each cartridge's name, its look and icons on a small home, and what it
 * changes. Nothing is added before "Add"; "Cancel" and Back add nothing. When they don't all fit, it says so and adds
 * none.
 */
@Composable
internal fun CartridgePreviewPage(
    ui: CartridgePreviewUi,
    systemIs24Hour: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    // Icons drawn for the mock-up are kept only while it shows, like the icon editor's.
    DisposableEffect(ui.icons) { onDispose { ui.icons?.endPreview() } }
    Column {
        BasicText(stringResource(R.string.cartridge_preview_text), style = MutedStyle)
        ui.cartridges.forEach { cartridge ->
            // As it is spelled: a name of someone's, not a heading of the settings'.
            BasicText(
                cartridge.name,
                style = TitleStyle.copy(color = PixelBuddyTheme.style.accent),
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() },
            )
            if (cartridge.addedAs != cartridge.name) {
                BasicText(stringResource(R.string.cartridge_preview_renamed, cartridge.addedAs), style = MutedStyle)
                Spacer(Modifier.height(8.dp))
            }
            Row {
                CartridgeMockup(
                    cartridge,
                    ui.icons,
                    systemIs24Hour,
                    Modifier.width(MockupWidth).height(MockupHeight),
                )
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    BasicText(stringResource(R.string.cartridge_parts), style = BodyStyle)
                    Spacer(Modifier.height(4.dp))
                    if (cartridge.brings.isEmpty()) {
                        BasicText(stringResource(R.string.cartridge_parts_none), style = MutedStyle)
                    }
                    cartridge.brings.forEach { item ->
                        BasicText("- " + stringResource(item.title), style = MutedStyle)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!ui.fits) {
            BasicText(
                stringResource(R.string.cartridges_import_full, CartridgeSettings.MAX_CARTRIDGES),
                style = BodyStyle,
            )
        }
        val count = ui.cartridges.size
        TextButton(
            pluralStringResource(R.plurals.cartridge_preview_add, count, count),
            { onAction(SettingsAction.AddPreviewedCartridges) },
            enabled = ui.fits,
        )
        TextButton(
            stringResource(R.string.cartridge_preview_cancel),
            { onAction(SettingsAction.CancelCartridgePreview) },
            color = TextColor,
        )
    }
}

/**
 * Home as [cartridge] would make it look, small: its sky and world, the clock in its colours and face, and a few apps
 * in its icon style. Only a picture: TalkBack says whose home it is, and the list next to it what changes.
 */
@Composable
private fun CartridgeMockup(
    cartridge: PreviewedCartridge,
    icons: IconRepository?,
    systemIs24Hour: Boolean,
    modifier: Modifier = Modifier,
) {
    val appearance = cartridge.appearance
    val look = appearance.look
    val is24Hour = appearance.clockFormat.is24Hour(systemIs24Hour)
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale) { MockupDay.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)) }
    val style =
        PixelBuddyTheme.style.copy(
            accent = Color(appearance.accent.argb),
            scanlines = appearance.scanlines,
            sky = appearance.sky.stops.map { Color(it) },
            dithering = appearance.dithering,
            pixelFont = appearance.font == AppFont.Pixel,
            clockFace = appearance.clockStyle.face,
            smoothSymbols = appearance.symbols == SymbolStyle.Smooth,
            roundCorners = appearance.corners == Corners.Round,
            text = Color(look.textArgb),
            textMuted = Color(look.secondaryArgb),
            clock = Color(look.clockArgb),
            movingSky = null,
            backdrop = null,
            background = null,
            backgroundStrength = appearance.backgroundShare,
        )
    val description = stringResource(R.string.cartridge_preview_mockup, cartridge.addedAs)
    val iconLook = IconLook(cartridge.iconStyle.style, pack = cartridge.iconStyle.iconPack)
    Box(
        modifier
            .clip(PixelShapes.large)
            .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        PixelBuddyTheme(style) {
            SkyPreview(
                appearance.backdropOn(LocalDate.now()),
                Modifier.matchParentSize(),
                strength = appearance.backgroundShare,
            )
            Column(Modifier.padding(12.dp)) {
                PixelClock(
                    text = if (is24Hour) "21:09" else "9:09",
                    contentDescription = "",
                    height = 40.dp,
                    shadow = if (appearance.clockShadow) PixelBuddyColors.Shadow else null,
                    time = MockupTime,
                    face = appearance.clockStyle.face,
                )
                BasicText(date, style = PixelText.small.copy(color = style.text), maxLines = 1)
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cartridge.apps.forEach { app ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (icons != null) {
                                PreviewIcon(app, icons, iconLook, original = false, size = MockupIcon)
                            } else {
                                Box(Modifier.size(MockupIcon).background(style.accent, PixelShapes.small))
                            }
                            Spacer(Modifier.width(8.dp))
                            BasicText(app.label, style = PixelText.small.copy(color = style.text), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private val MockupWidth = 156.dp
private val MockupHeight = 264.dp
private val MockupIcon = 28.dp
private const val MOCKUP_APPS = 4
private val MockupDay: LocalDate = LocalDate.of(2026, 11, 6)
private val MockupTime: LocalTime = LocalTime.of(21, 9)

/**
 * Adds the cartridges of [archive] to the [settings] with [onUpdate], their pictures into [customIcons] and
 * [backgrounds]; what it says about it. A file of your own (#335) adds as it is, its apps waiting for their install.
 * One someone gave you (#336) gets this phone's [installed] apps, without those it doesn't have, and this phone's own
 * where they left something out, taken as it is when it goes in.
 */
internal suspend fun addCartridges(
    archive: CartridgeArchive.Archive,
    settings: Flow<Settings>,
    installed: List<LauncherApp>,
    customIcons: CustomIconStore?,
    backgrounds: BackgroundStore?,
    ioDispatcher: CoroutineDispatcher,
    onUpdate: ((Settings) -> Settings) -> Unit,
): CartridgeFileMessage {
    val now = settings.first()
    val count = archive.cartridges.size
    // Before the pictures: none is kept for cartridges that don't fit.
    if (!CartridgeArchive.fits(now, count)) {
        return CartridgeFileMessage(R.string.cartridges_import_full, count = CartridgeSettings.MAX_CARTRIDGES)
    }
    val leftOut = archive.leftOut
    if (leftOut == null) {
        val cartridges = withContext(ioDispatcher) { CartridgeArchive.withPictures(archive, customIcons, backgrounds) }
        onUpdate { CartridgeArchive.added(it, cartridges) }
        return CartridgeFileMessage(R.plurals.cartridges_imported, plural = true, count = count)
    }
    // Their apps first, so only the pictures of apps this phone has are kept; this phone's own come after.
    val own = CartridgeSharing.own(now)
    val matched =
        archive.with(
            archive.cartridges.map { it.copy(content = CartridgeSharing.matched(it.content, own, installed)) },
        )
    val cartridges = withContext(ioDispatcher) { CartridgeArchive.withPictures(matched, customIcons, backgrounds) }
    onUpdate { current ->
        val mine = CartridgeSharing.own(current)
        val whole = cartridges.map { it.copy(content = CartridgeSharing.filled(it.content, leftOut, mine)) }
        CartridgeArchive.added(current, whole, fromSomeoneElse = true)
    }
    return CartridgeFileMessage(R.plurals.cartridges_added, plural = true, count = count)
}

/**
 * Hands the cartridge [id] of [settings] with only [items] (#336) to Android's share sheet as a file of
 * [CartridgeArchive.MIME_TYPE]: written into its own folder in the cache's shared folder, which only the app the user
 * picks may read, in place of the one shared before. Only ever called from the user's tap on "Share". False if it
 * couldn't be written.
 */
internal suspend fun Context.shareCartridge(
    settings: Settings,
    id: String,
    items: Set<ShareItem>,
    customIcons: CustomIconStore?,
    backgrounds: BackgroundStore?,
    ioDispatcher: CoroutineDispatcher,
): Boolean {
    val cartridge = settings.cartridges.cartridge(id) ?: return false
    val file =
        withContext(ioDispatcher) {
            val folder = cartridgeShares()
            // The one shared before has had its time: one share's file at a time.
            cleanCartridgeShares(olderThanMillis = 0)
            try {
                folder.mkdirs()
                val file = folder.resolve(cartridgeFileName(cartridge.label))
                val written =
                    file.outputStream().use {
                        CartridgeArchive.writeShared(settings, id, items, customIcons, backgrounds, it)
                    }
                file.takeIf { written }
            } catch (_: IOException) {
                // E.g. the storage is full: nothing to share (#242).
                null
            }
        } ?: return false
    val uri = FileProvider.getUriForFile(this, "$packageName$SHARE_AUTHORITY", file)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(CartridgeArchive.MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.cartridge_share_subject, cartridge.label))
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.cartridge_share_message))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // So the share sheet's preview may read it too.
    send.clipData = ClipData.newRawUri(null, uri)
    startFirstAvailable(Intent.createChooser(send, getString(R.string.cartridge_share_title, cartridge.label)))
    return true
}

/** Where shared cartridges are written (#336): a folder of their own in the cache's shared folder. */
internal fun Context.cartridgeShares(): File = File(cacheDir, SHARED_DIR).resolve(CARTRIDGE_SHARES)

/**
 * Deletes the cartridges shared longer ago than [olderThanMillis] (#336): by then the app they went to has read them.
 * Blocking.
 */
internal fun Context.cleanCartridgeShares(olderThanMillis: Long = SHARE_KEPT_MILLIS) {
    val before = System.currentTimeMillis() - olderThanMillis
    cartridgeShares().listFiles()?.forEach { if (it.lastModified() <= before) it.delete() }
}

/** The shared folder's subfolder for cartridges, which [ShareFileProvider] gives their own type. */
internal const val CARTRIDGE_SHARES = "cartridges"

/** Long enough for any app to have read a file it was given, also one that uploads it in the background. */
private val SHARE_KEPT_MILLIS = TimeUnit.HOURS.toMillis(1)
