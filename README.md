# PixelBuddy

[![CI](https://github.com/nobuddyorg/PixelBuddy/actions/workflows/ci.yml/badge.svg)](https://github.com/nobuddyorg/PixelBuddy/actions/workflows/ci.yml)
[![CodeQL](https://github.com/nobuddyorg/PixelBuddy/actions/workflows/codeql.yml/badge.svg)](https://github.com/nobuddyorg/PixelBuddy/actions/workflows/codeql.yml)
[![Latest release](https://img.shields.io/github/v/release/nobuddyorg/PixelBuddy)](https://github.com/nobuddyorg/PixelBuddy/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-orange.svg)](LICENSE)

**Turn your Android home screen into a calm, retro pixel-art game screen.**

PixelBuddy is a free, open-source Android launcher: a pixel clock, your battery as a game-style HP bar, a dithered
sunset sky and every app icon redrawn in pixels or neon lines. No ads, no tracking, no accounts.

If you like, home becomes a calm pixel world that gets quieter the less you use your phone. Clouds drift over the sky
and gather while you use apps, clear when you put the phone down, and the stars come out after a calm evening. A small
pixel pet naps when it's calm. It is all off until you turn it on, shows numbers only if you ask for them, and what it
reads stays on your phone.

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home: pixel clock, date, battery HP bar, weather, pixelated favorites on the dithered sky, alphabet rail">
  <img src="docs/screenshots/home-retro-world.png" width="200" alt="Home with a retro world over the sky, a pirate island with a ship, and the pixel pet asleep next to the search">
  <img src="docs/screenshots/home-neon.png" width="200" alt="Home with the icons drawn as neon lines over a synthwave highway">
  <img src="docs/screenshots/rail.png" width="200" alt="Dragging along the alphabet rail shows the apps of a letter">
  <img src="docs/screenshots/search.png" width="200" alt="Search with highlighted matches">
  <img src="docs/screenshots/icon-editor.png" width="200" alt="Icon style editor with live preview and presets">
</p>

<sub>Real apps on an Android emulator, captured by the
[README screenshots](.github/workflows/readme-screenshots.yml) workflow. App names and icons belong to their
respective owners; PixelBuddy isn't affiliated with them.</sub>

**[⬇ Download the latest APK](https://github.com/nobuddyorg/PixelBuddy/releases/latest)** · Android 10 or newer ·
under 5 MB · English and German

> **Status:** [1.0](https://github.com/nobuddyorg/PixelBuddy/releases/tag/v1.0.0), the first complete version, is
> out. What comes next is in the [open issues](https://github.com/nobuddyorg/PixelBuddy/issues); expect changes
> between releases.

## Contents

- [What is a launcher?](#what-is-a-launcher)
- [Features](#features)
- [Install](#install)
- [Using it](#using-it)
- [Going back to your old home screen](#going-back-to-your-old-home-screen)
- [FAQ](#faq)
- [Support](#support)
- [For developers](#for-developers)

## What is a launcher?

A launcher is the app that *is* your home screen: what you see when you unlock the phone or press Home, and where
you find and start your other apps. Every phone comes with one (on Samsung it's *One UI Home*).

Installing PixelBuddy **doesn't remove or change anything else**: your apps, data, notifications and lock screen stay
as they are. It only replaces the look of the home screen and the app list, and you can switch back at any time
([how](#going-back-to-your-old-home-screen)).

## Features

- **Home:** big pixel clock, date, battery as an HP bar and optional weather; your favorite apps; a compact alphabet
  low by the screen edge, where your thumb is, to jump to any app, with a small vibration per letter. It can leave out
  the letters without apps. It is also beside the long lists of apps in the settings, e.g. to add apps to a group.
- **Search:** swipe up and type; before you type it shows your most used apps, counted on the phone. Finds apps,
  their shortcuts, your groups, settings pages and, if you allow it, contacts; it forgives missing accents and matches
  word starts and initials (`wa` → WhatsApp). Nothing found? It searches the web instead, or, with a tap,
  the map, the Play Store, YouTube or Spotify, whichever of them are installed. Prefer scrolling? Any gesture
  can open the list of all apps, A to Z, instead.
- **App groups:** put apps together, like games, chats or work, under a pixel symbol. Groups sit at the top, at the
  bottom or A to Z in the list of all apps and open in place or as a pop-up; their apps show only there, or in the
  list too. The alphabet has a ■ for them, the search finds them by name, and apps that name their category get groups
  suggested, added only with a tap. A group can sit among your favorites too, and so can one entry with all groups.
  Groups and the apps in them are sorted A to Z or in your own order, which each group can choose for itself.
- **Pixel icons:** every app icon pixelated in one of five presets or drawn as glowing neon lines, or your own style
  made in the live editor, or the apps' original icons for less retro: in the phone's shape, a circle, squircle,
  rounded or plain square, also themed in one color. Single apps can get their own style, a picture of your choice or a name of your own; the
  search still finds them by their old one. Icon packs made for other launchers (ADW, Nova) work too: a whole pack,
  drawn in your icon style, or one of its icons picked for a single app.
- **Your look:** accent colors, six sky gradients or a sky that follows the sun (night, dawn, day, dusk), dithering,
  CRT scanlines, clock, text and icon sizes. A retro world can lie over the sky, inspired by the levels of classic
  games: a pirate island with a ship at anchor, a crooked cartoon land where a tentacle peeks out, rainy noir
  rooftops under a neon sign, a haunted mansion on a hill, an old forest with a mossy stone arch, a mine at the
  foot of the mountains with a forge and a rolling cart, a castle ruin over a lava lake, a sunken city under the sea, a desert of dunes and pyramids, a synthwave highway into a striped sunset, deep space with a ringed planet, a walled city of the old tales with a domed palace and lanterns or a mushroom land of round hills and giant toadstools; it is lit by the sky and moves as the moving sky does. Lively, most worlds keep a rare surprise or two, a few times an hour at most: a three-headed monkey, a genie, a toilet that pops in with a flash, a flying car between the towers, a meteor behind the mansion, a dwarf out of the tunnel, a princess waving from her tower, a diver in a brass helmet, a mummy peeking out of a pyramid, a sports car leaving a line of light, an astronaut tumbling round the planet, and more; a gesture can call one up at once. The worlds are picked from cards that each show the world's landmark; a tap shows the world full size over the sky, by day, at dusk or at night, moving as set, with a few app names over it and a button for its surprise, before you choose it. With *World of the day* home shows another world each day, switching at midnight and going through all the worlds you checked before one comes again, from nothing but the phone's date. The sky can also become your wallpaper (home and lock screen); kept in sync, it follows the sun and the world of the day also while the phone is locked. *Background strength* pushes the whole background further back, down to faint, while the names, the clock and the pet stay as they are; the wallpaper follows. Less retro
  if you like: one tap on "How retro?" (Retro, Mixed or Clean) sets it all, or choose each: the phone's font instead
  of the pixel font, a pixel, slim or analog clock, a smooth battery and weather instead of pixel art, and a picture
  of your own instead of the sky, as it is or made retro in big pixels and few colors, or the phone's own wallpaper
  (a live one too), darkened so the text stays readable.
- **A calm pixel world (opt-in):** a moving sky lets pixel clouds drift and stars twinkle over home, with the moon in
  its real phase; lively, birds, a rare UFO, the weather (rain, snow, lightning, fog, a rainbow) and the seasons join
  in. A small pixel pet (you choose its kind: critter, pup, bunny, robot, slime, baby dragon, ghost, owl, frog, penguin,
  hamster, crab or octopus) sits next to the search and now and then walks a few steps along the bottom: it sleeps at
  night,
  snacks while the phone charges, gets tired on a low battery, says hello when you tap it and, if you long-press it, gets a treat, a
  pet or a game of ball; if you like, it gets a little dizzy and wobbly after a busy half hour on the phone and better by itself
  once you put it down; where it stands and how big it is are up to you; if you like, after a calm
  night it has now and then found something small for its shelf, and now and then it takes one from there and plays
  with it for a few seconds. If you like, the sky also
  reacts to your day: clouds gather while you use your phone and clear when you put it down, the stars come out after a
  calm evening, and a storm cloud hints that a time limit is near; the pet naps when it's calm. The sky is the feedback:
  numbers only if you choose *Details on tap*, then a tap on empty sky shows your day, and *Week in skies* shows the
  last seven days as seven small skies, to look back on or to share as a picture. Everything is worked out on the phone
  and nothing leaves it unless you share it; one switch turns the whole world off.
- **For tinkerers:** Settings → Advanced sets the clock, text, icon and alphabet sizes to the exact dp or sp, the
  margins and gaps, and the colors of the text and the clock, from colors that stay readable on every sky. Each
  value is automatic until you set it, so nothing changes otherwise. The music controls have their own: the size of
  the cover, the buttons and the text, and the space above and below them (Settings → Notifications & media).
- **Settings that are easy to find:** grouped into look, home screen, behavior and more, with a search that finds
  every page and setting by name, in the phone's language. Long-press the clock, the weather, the next event or the
  music controls to go straight to their settings.
- **Cartridges:** saved setups, like a game save, e.g. Work or Night: favorites and hidden apps, look, icon style,
  gestures, focus mode or time limits, whichever you choose. Put one in from the slot under the date and home changes
  at once; eject it and your usual setup comes back. What you change while one is in stays in it. Or write it to an NFC
  sticker for the desk or the nightstand: hold the phone to it and the cartridge goes in. A cartridge can also go in by
  itself when the phone joins its Wi-Fi or arrives at its place, checked only while home is on screen; one you pick by
  hand or with its tag stays until the next change. None until you make one. Export one cartridge, or all, as a small
  file to keep or take to another phone, with its pictures; importing one adds its cartridges next to yours and never
  replaces one ("Work (2)" if the name is taken). Its NFC tags, Wi-Fi and places stay on the phone they were set up on.
  Or share a cartridge with a friend through the share sheet: a list shows what goes along, with your favorites, hidden
  apps, groups, focus mode, time limits and own pictures left out unless you tick them. Opened with PixelBuddy, it shows
  a preview of its look on a small home first, and is added only if your friend wants it; apps they don't have are
  skipped.
- **Extras (all off until you turn them on):** notification dots on the app icons, with the newest in the app's menu,
  music controls, your next calendar event, one widget, double tap to lock the screen, a round floating button with
  three actions you choose, swipe sideways to open an app you choose, a short wait to breathe before chosen apps open,
  daily time limits for apps you choose, a focus mode that pauses distracting apps for a while or on a schedule, with a
  pixel countdown.
- **Private by design:** no tracking, no ads, no accounts. PixelBuddy's only network access is the optional weather.
  Extras that need an access Android gives in its own settings (the lock service, notification access, usage access)
  say what it reads and ask you first, and so does a cartridge's Wi-Fi or place before Android asks for precise
  location.
  Details in [PRIVACY.md](PRIVACY.md).
- **Light on the battery:** nothing scheduled, nothing read while home isn't on screen. The only services are the two
  you can turn on in Android's settings: the screen lock and the notification access for dots and music controls.
- **Accessible:** TalkBack labels, large touch targets, tested with large fonts and display sizes.

<img src="core/design-system/src/test/screenshots/MovingSky_habits.png" width="400" alt="Four pixel skies: calm and clear, busy and cloudy, a storm cloud when a time limit is near, a starry night after a calm evening">

<p>
  <img src="core/design-system/src/test/screenshots/Backdrop_haunted_mansion.png" width="150" alt="Retro world: a haunted mansion on a hill at dusk">
  <img src="core/design-system/src/test/screenshots/Backdrop_mushroom_land_day.png" width="150" alt="Retro world: a mushroom land by day">
  <img src="core/design-system/src/test/screenshots/Backdrop_lava_castle_dragon.png" width="150" alt="Retro world: a lava castle at night, a dragon on its tower">
  <img src="core/design-system/src/test/screenshots/Backdrop_space_astronaut.png" width="150" alt="Retro world: a ringed planet in deep space, an astronaut tumbling round it">
  <img src="core/design-system/src/test/screenshots/Backdrop_arabian_nights_day_genie.png" width="150" alt="Retro world: Arabian nights by day, a genie out of the lamp">
</p>

<sub>Rendered by the app's own sky and world code in the screenshot tests.</sub>

## Install

PixelBuddy isn't in Google Play yet ([planned](https://github.com/nobuddyorg/PixelBuddy/issues/75)). You install it
directly as an *APK*, the file format Android apps come in. This is called *sideloading* and is safe as long as the
file comes from the official [releases page](https://github.com/nobuddyorg/PixelBuddy/releases).

1. On your phone, open the [latest release](https://github.com/nobuddyorg/PixelBuddy/releases/latest) and tap
   `PixelBuddy-vX.Y.Z.apk` under *Assets* to download it.
2. Open the downloaded file. Android asks whether your browser (or file manager) may *install unknown apps*: allow
   it for this install. You can turn it off again afterwards.
3. Tap **Install**, then **Open**. A short setup lets you make PixelBuddy your home screen, pick favorites and choose
   the weather; every step can be skipped.

PixelBuddy also shows in your app list. Opened there while it isn't your home screen yet, it shows its home and offers
to become your home screen; once it is, it opens its settings.

Needs Android 10 or newer. The main test phone is a Galaxy S24 (One UI 9); it is also tested on emulators with
Android 10, 13 and 17.

**Samsung phones:** if the install is blocked, *Auto Blocker* is on (Settings → Security and privacy → Auto Blocker).
Turn it off for the install and back on afterwards, or install over USB as shown below.

### Updating

Install the new release's APK the same way, over the old one; your settings stay. PixelBuddy has no updater of its
own and never asks the internet for new versions.

To hear about new versions without a GitHub account, use [Obtainium](https://github.com/ImranR98/Obtainium), an
open-source app: add `https://github.com/nobuddyorg/PixelBuddy` as an app there. It checks this repository's releases,
tells you about a new one and installs its APK over the old one; the signing key is the same, so your settings stay.
With a GitHub account, *Watch → Custom → Releases* on this repository notifies you too.

<details>
<summary><b>Advanced: verify the download, install over USB, developer verification</b></summary>

#### Verify the download

Download `SHA256SUMS` from the same release next to the APK, then:

- checksum: `sha256sum --check --ignore-missing SHA256SUMS` (macOS: `shasum -a 256 -c --ignore-missing SHA256SUMS`);
  it also lists the release's R8 mapping, which you don't need to download
- provenance (built by this repository's release workflow):
  `gh attestation verify PixelBuddy-vX.Y.Z.apk --repo nobuddyorg/PixelBuddy`
- signing certificate: `apksigner verify --print-certs PixelBuddy-vX.Y.Z.apk` must show the SHA-256 digest
  `b1bf8fba5de420e031246510c205196c0cd59fff48aa3ace7b058fe76205fa98`

Updates must be signed with the same key, which is why an APK from anywhere else won't install over the official one.

#### Install over USB

With [ADB](https://developer.android.com/tools/adb) and USB debugging enabled on the phone:

```sh
adb install -r PixelBuddy-vX.Y.Z.apk   # -r keeps your settings when updating
```

This also works with Samsung's Auto Blocker on.

#### Google developer verification

Google is rolling out [developer verification](https://developer.android.com/developer-verification) for apps on
certified Android devices: since 30 September 2026 in Brazil, Indonesia, Singapore and Thailand, worldwide from 2027.
PixelBuddy is registered ([#18](https://github.com/nobuddyorg/PixelBuddy/issues/18)): the package
`io.github.nobuddyorg.pixelbuddy` and the release signing certificate above, so installs and updates from GitHub
Releases keep working as described. Only APKs signed with that certificate count; a build you sign yourself is
unregistered and needs ADB (`adb install -r`) or Android's advanced flow for unverified developers.

</details>

## Using it

The most important gestures:

| On home | Does |
|---|---|
| Tap an app | Opens it |
| Long-press an app | Its newest notification and shortcuts (e.g. "New message"), favorite, move, add to a group, edit icon, rename, wait before opening, hide, turn work apps off or on (a work app), app info, uninstall |
| Tap or drag the alphabet rail (low on the right) | All apps, at that letter, or ■ at your groups (◄ Back returns) |
| Tap or drag the alphabet beside a list of 15 or more apps in the settings or the first setup | That letter's apps, e.g. to add them to a group |
| Swipe up / ▲ Search | Search, rising with your finger once it has moved a little; a short click, like a key press, tells you that letting go opens it. It starts with your most used apps; Enter opens the top match, or searches the web when no app matches |
| Swipe down | Notifications |
| **Long-press empty space** | **Settings** (the search at the top finds any setting) |

<details>
<summary>More</summary>

| On home | Does |
|---|---|
| Tap / long-press a group in the list of all apps | Opens or closes it in place, or opens it as a pop-up if chosen / edits it: name, symbol, apps (Settings → App groups); a closed one shows its apps' notification dot (opt-in) |
| Tap / long-press a group among the favorites | Opens it there, in place or as a pop-up / its menu: move, remove from the favorites, edit. Turn it on in the group's editor, or for one entry with all groups in Settings → App groups |
| Double-tap empty space | Nothing, or e.g. lock the screen (opt-in) |
| Swipe left / right | Nothing, or e.g. open an app you choose (opt-in) |
| Tap / swipe up on / long-press the round floating button | All apps / Android's quick settings / the settings, or what you choose for each, like for any gesture: e.g. lock the screen, open the power menu, switch the flashlight or open a group. It sits at the bottom right, beside the alphabet, and never covers ▲ Search, the letters or the pet; choose its icon, its side and how far it is from the edges (opt-in, Settings → Gestures → Floating button) |
| A dot on an app's icon | It has notifications; long-press it to read, open or dismiss the newest (opt-in) |
| "Notification access missing" below the date | Dots or music controls are on without Android's notification access: tap to allow it |
| Play/pause, skip below the date | Controls the playing music or podcast (opt-in); paused, they go after 5 minutes |
| Swipe the music controls aside | Hides them, the music plays on; they come back when something new plays (or switch them off and on) |
| Tap the next event below the date | Opens it in the calendar (opt-in); today's and tomorrow's events |
| Tap the next alarm below the date | Opens the alarms; shown from 12 hours before it rings, set by any app (opt-in, Settings → Clock & typography) |
| A widget with the favorites | Any app's widget, above or below them (Settings → Widget) |
| Tap the clock / the date / the battery / the weather | Alarms / calendar / battery usage / refresh (or an app you choose) |
| Long-press the clock / the weather / the next alarm / the next event / the music controls | Their settings page |
| The last used app | Shown above or below the favorites with a colored outline, rounded like the icons or square (opt-in, Settings → Clock & typography) |
| Open an app after a wait | A few seconds to breathe, then ► Open or ◄ Cancel. Only when opened from PixelBuddy (also by a gesture, a shortcut or the notification in the app's menu), not from Android's notification shade (opt-in per app, Settings → Wait before opening) |
| An app's icon losing its color | Its daily time limit is being used: the color drains a little with every minute, no bar, no numbers. Once the time is up the icon is gray and opening it from PixelBuddy asks "Open anyway?" first, or only grays it if you choose. A launcher can't stop an app opened elsewhere (opt-in, Settings → Time limits) |
| "Usage access missing" below the date | Time limits are on without Android's usage access: tap to allow it |
| "► Make PixelBuddy your home app" below the date | PixelBuddy isn't your home screen yet (opened from the app list): tap to make it one, or *Not now* until you open it again. The top of Settings offers it too |
| A pixel countdown below the date | Focus mode is on: the apps you chose are hidden, grayed out or ask first until it ends. Started for 25 min to 4 h, or by up to three weekday schedules (opt-in, Settings → Focus mode) |
| Tap the focus countdown | End focus early, after a 10-second wait you can still call off; long-press it for its settings |
| A pixel cartridge and a name below the date | The cartridge that is in, or "No cartridge": tap it to put another one in or eject it, long-press it for its settings. Only once you made one (Settings → Cartridges, where the slot can be hidden too) |
| Hold the phone to a cartridge's NFC tag | Puts that cartridge in, also while another app is open; the phone must be unlocked. Write one with *Write an NFC tag* in the cartridge's settings: any writable sticker works, such as an NTAG213. The tag holds only a random number and PixelBuddy's name. Only on phones with NFC |
| A cartridge goes in by itself | The phone joined one of its Wi-Fi networks (a cartridge's page → Wi-Fi → *Add the Wi-Fi you're on*, which asks for precise location: Android tells an app the Wi-Fi's name only with it), or you arrived at its place (a cartridge's page → Place → *Use where you are now*, within 100 m to 1 km). It comes out when you leave, unless you picked another one by hand or with its NFC tag meanwhile; where both apply, the Wi-Fi goes first. Only while home is on screen: the Wi-Fi is followed while you look, where you are is checked as home comes on screen, so a change while you were away counts when you come back |
| The sky | Pixel clouds drift, stars twinkle and the moon shows its real phase. Lively, now and then a shooting star, a satellite or an aurora at night, birds and a balloon, blimp or paper plane by day, and a rare UFO that zips away when you tap it; with the weather on, its rain, snow, lightning, fog or a rainbow; and the season's leaves, snowflakes or fireflies. Each can be turned off. Only while you look at home (opt-in, Settings → Pixel world) |
| Tap the pixel pet (next to ▲ Search) | It says hello at once: two little hops and a heart, with its name if it has one, wherever it stands. While home is on screen it does a little something every few seconds: blinks, looks around, hops, breathes in its sleep, and now and then walks a few steps left or right along the bottom, never onto ▲ Search or the letters. Long-press it to give it a treat, brush it, play ball, wash it, tuck it in or brush its teeth, each a little scene of a few seconds: a drumstick drops by its side, it takes it to its mouth, bites and chews it down to the bone and throws the bone off the screen; a brush sweeps over its ears, stroke after stroke, until it shines; a ball lands right by its side, on the side it faces or the one with room, and bounces there, and it fetches it at once, drops it and kicks it off the screen, or, asleep, keeps it up on its head and heads it away; water rains on its head, its eyes squeezed shut, shampoo drops on it from a squeezed bottle, it is scrubbed into foam with bubbles rising, rinsed, and shakes itself dry; a blanket drops over it and it naps a few breaths, then pushes it off refreshed; a toothbrush brushes its grinning teeth to and fro, froth and bubbles and all, and after a gargle from a glass of water its teeth shine. Each ends on a heart, and asleep it wakes up for a moment and then dozes off again; nothing is counted, and nothing changes if you never do. If you choose *Dizzy after a busy phone*, its eyes turn into spinning spirals after a busy half hour on the phone and it wobbles unsteadily from side to side, a little from 20 minutes in apps, further and faster the longer it goes on; *Dizzy from* sets how soon, from 10 minutes to an hour; it gets better by itself, bit by bit, once you put the phone down. You can choose its kind (critter, pup, bunny, robot, slime, baby dragon, ghost, owl, frog, penguin, hamster, crab or octopus) and its color. Under *Position and size* you can put it at the left or right, make it small, normal or large, raise or lower it a few dp and set the left and right edges it walks between. It sleeps at night, snacks while the phone charges and gets tired on a low battery; it holds still without animations or in battery saver (opt-in, Settings → Pixel world) |
| Clouds gather, stars come out | The sky reacts to your day: more and grayer clouds the more you used apps in the last half hour (fewer during focus mode, and for a while after you let an app go at the wait before opening), stars after a calm evening, a storm cloud while a time limit is near, one light cloud past your daily goal. Also without the moving sky, as a still picture (opt-in with usage access, Settings → Pixel world) |
| Tap empty sky | *Your day*: what the sky says, today's time in apps, the last hour, the unlocks and your daily goal; the numbers the sky is drawn from, nothing more is read or kept (opt-in, *Details on tap* in Settings → Pixel world) |
| The alphabet | Its letters' size, how they curve around your finger (not at all, gentle, medium or strong) and how far they keep from it, only while touched (on home; the list of all apps and the settings' lists always show them), and only the letters with apps (Settings → Clock & typography) |
| Sizes, gaps and text colors | Exact to the dp: clock, text, icons, alphabet, margins and gaps, and the colors of the text and the clock (opt-in, Settings → Advanced); the music controls' cover, buttons, text and the space above and below them (Settings → Notifications & media) |

Each swipe (up, down, left, right), the double tap, the triple tap, the long press and the floating button can open the
search, the list of all apps, the notifications, Android's quick settings, the settings, a group or all groups (as a
pop-up) or an app you choose, list the cartridges or put the next one in, start a focus, lock the screen, open Android's
power menu (to restart or turn off the phone), its recent apps, its volume slider or its switches for Wi-Fi and mobile
data, take a screenshot, switch the flashlight, play or pause music or skip to the next track, open the camera, the
alarms, the timers or the voice assistant, or show a surprise (one of the world's rare surprises plays at once, whatever
its motion; not with Android's animations off): Settings → Gestures, which also turns off the click as the search opens.
The ▲ Search button (it stays while no gesture opens the search; hidden, the list of all apps has no ◄ Back either, so
Android's Back or ★ on the alphabet returns), the most used apps (off: the search starts with every app, and what was
counted is deleted) and what the search finds besides apps (shortcuts, settings pages, contacts, the web) are under
Settings → Search on home. The most used apps only count apps opened from PixelBuddy, not ones opened from a
notification in Android's shade or another home app. Sideways swipes work on the favorites, not from the screen edges
(that's Android's Back). Locking the screen, the power menu, the recent apps and screenshots need PixelBuddy's lock
service, an accessibility service that does nothing else: the settings explain it and ask before Android's accessibility
settings open (see [PRIVACY.md](PRIVACY.md)). Focus mode, like the wait before opening, only works where PixelBuddy
opens apps (home, the list, the search with its "Search YouTube for …" lines and the web search, gestures, shortcuts):
notifications, widgets, recent apps and other home apps still open them. Taps on the clock, the date, the next event and
the battery, the map search and contacts open whatever app takes them, so they aren't held.

</details>

The first-start setup can be run again from Settings → About. **Settings → Back up & move** exports everything to one
file, handy for a new phone. Single cartridges have their own export and import (Settings → Cartridges), which adds
them instead of replacing your settings. With the Google Drive app installed, *Export to Google Drive* and *Import from Google
Drive* save it there through the normal file picker (the first time, pick Drive in the picker's ☰ menu).

**Moving between the GitHub and the Google Play version:** they are signed differently, so one can't update the
other. Export your settings (e.g. to Google Drive), uninstall PixelBuddy, install the other version, import.

## Going back to your old home screen

- **Switch:** PixelBuddy's settings → *Use another home app* (or Android's Settings → Apps → Choose default apps →
  Home app), and pick your old launcher (on Samsung: *One UI Home*). PixelBuddy stays installed and keeps your settings; to switch back, open it from your app list and tap
  *Make PixelBuddy your home app*.
- **Remove:** Settings → Apps → PixelBuddy → Uninstall. Android falls back to the phone's own launcher.

## FAQ

**Is it free?** Yes, completely, and open source under the [MIT License](LICENSE). No ads, nothing to unlock. The
only purchase is an optional coffee for the developer (see [Support](#support)), which changes nothing in the app.

**Why does Android warn me about "unknown apps"?** Android warns about every app that doesn't come from a store.
The APKs here are built and signed by this repository's GitHub workflow from the public source code; you can check
that yourself (see *Advanced* under [Install](#install)).

**What permissions does it need?** Internet and coarse location for the optional weather, plus a few launcher basics
(set the wallpaper, open the notification shade, ask to uninstall an app, NFC for cartridge tags). Optional features
like contacts in search, notification dots, time limits or the sky that reacts to your day ask only when you turn them
on; precise location (with coarse, as Android wants) only when you add a Wi-Fi or a place to a cartridge, and never in
the background. The full list with reasons is in [PRIVACY.md](PRIVACY.md#permissions).

**Do cartridges switch in the background?** No. An NFC tag puts its cartridge in only when you hold the unlocked phone
to it. A cartridge's Wi-Fi is followed, and where you are is checked for its place, only while home is on screen,
without Google Play services or background location. Arriving or leaving while you were in another app counts when you
come back to home, which for a launcher is right after unlocking.

**Music controls or notification dots show nothing?** They need Android's notification access: Settings →
Notifications & media explains it and, once you agree, opens Android's page for it; home says so below the date while
it's missing. Installed the APK from GitHub on Android 13 or newer? Android may call it a restricted setting: App info
→ ⋮ → Allow restricted settings, then allow the access again. Some apps, such as some video apps, don't tell Android
what they play, so no controls show for them.

**Time limits show nothing?** They need Android's usage access: Settings → Time limits explains it and, once you
agree, opens Android's page for it; home says so below the date while it's missing. On an APK from GitHub, Android 13
or newer may call it a restricted setting too (see above). Apps in a work profile can't get a limit: Android keeps
their use apart.

**Work profile, clones, private space?** Apps from a work profile show with "Work" after their name and a small
briefcase on their icon, and app clones (Android 15 or newer) with "Clone" and two small squares, so a favorite without
its name is told apart from its personal twin. Long-press a work app → Turn off work apps (or on) pauses the whole work
profile, as Android's own switch does; Android may ask for the work profile's lock first. Android's private space isn't
supported: PixelBuddy doesn't ask Android for it, so
its apps don't show on home or in the search. Open them from the private space itself, through its notifications or
Recents, or with a home app that supports it.

**Can apps add shortcuts to home?** Yes, e.g. a browser's "Add to home screen" or a chat. PixelBuddy asks first; an
added shortcut then joins your favorites and shows in its app's long-press menu and in the search. Long-press it among
the favorites to move it or remove it from the favorites (+ in its app's menu brings it back), or ✕ in its app's menu
to remove it from home. It stays on this phone: exported settings and cartridges carry it, but another phone gets them
without it, as Android lets only the phone it was added on open it.

**Will it drain my battery?** No. It runs nothing in the background but one short alarm when a wallpaper kept in sync
with the sky changes (at midnight, or with the sun); weather is only refreshed when the home screen opens. The optional moving sky only moves while you look at home, a few steps a second, and stands still in battery
saver. The pixel pet does a little something every few seconds while you look at home (a few frames, then a rest of 2 to
5 seconds in which nothing is drawn), never behind an app, and holds still in battery saver. The sky that reacts to your
day reads the usage access only while home is visible, every few minutes, and stores nothing. A cartridge's NFC tag
needs nothing running either: Android starts PixelBuddy for its own tags. A cartridge's Wi-Fi is followed only while
home is on screen, and where you are is checked for its place once as home comes on screen, with at most one new fix
every 10 minutes.

**Does it change my lock screen?** Only if you choose to use the pixel sky as your lock screen wallpaper.

**Something doesn't work. Where do I report it?** PixelBuddy is a one-person hobby project and doesn't take issues or
feature requests (see [Contributing](#contributing)). Security problems are the exception: report them privately as
described in [SECURITY.md](SECURITY.md).

## Support

PixelBuddy is free and stays free. If you like it, you can [buy me a coffee](https://buymeacoffee.com/nobuddy) ☕.
A coffee unlocks nothing. In the app it's under Settings → About: the GitHub version opens that page in the browser,
the Google Play version sells the coffee through Google Play.

## For developers

PixelBuddy is written in Kotlin with Jetpack Compose, in small modules: a pure-Kotlin pixel engine that turns icons
into pixel art, app search, data storage, weather (the only module that uses the network) and the home and settings
screens. No DI framework, no navigation library, no database. The [plan](docs/PLAN.md) has the architecture and all
decisions.

### Build

Requirements: JDK 17 or newer and the Android SDK with platform `android-37.2` (Android Studio installs it on first
sync).

```sh
./gradlew :app:assembleGithubDebug                                # debug APK (installs next to a release as …pixelbuddy.debug)
./gradlew spotlessCheck ciCheck -Proborazzi.test.verify=true      # what CI checks with Gradle
```

CI also runs Python checks and emulator tests; the full list is in [CONTRIBUTING.md](CONTRIBUTING.md#commands).

There are two builds: `github` (the APK on GitHub Releases) and `play` (the App Bundle for Google Play, the only
one with Google Play Billing for the coffees, see [Support](#support)).

More commands, code style and how to update dependencies: [CONTRIBUTING.md](CONTRIBUTING.md).

### Contributing

PixelBuddy is a personal hobby project and doesn't accept outside pull requests, issues or feature requests; they
are closed without review. Security problems are the exception: report them privately as described in
[SECURITY.md](SECURITY.md). Want to change something? Fork it: [CONTRIBUTING.md](CONTRIBUTING.md) has why, local
setup, and the checks CI runs.

### Project documents

| Document | Contents |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | Decisions, architecture, known constraints |
| [CONTRIBUTING.md](CONTRIBUTING.md) | No outside contributions, forking, setup, commands, code style |
| [PRIVACY.md](PRIVACY.md) | What data PixelBuddy uses and sends (almost nothing) |
| [SECURITY.md](SECURITY.md) | Supported versions and how to report a vulnerability privately |
| [docs/RELEASING.md](docs/RELEASING.md) | Release workflow, signing key, APK size budget (maintainers) |
| [docs/PLAY.md](docs/PLAY.md) | Google Play listing, policy forms, accessibility declaration (maintainers) |
| [LICENSE](LICENSE) | MIT |
