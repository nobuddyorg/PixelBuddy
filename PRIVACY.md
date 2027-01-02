# Privacy policy

This privacy policy covers PixelBuddy (`io.github.nobuddyorg.pixelbuddy`), both the version on GitHub Releases and the
one on Google Play. PixelBuddy is developed by NoBuddy ([github.com/nobuddyorg](https://github.com/nobuddyorg)). In the
app, Settings → About → *Privacy policy* opens this page.

PixelBuddy is a launcher. It shows your apps and starts them; it does not collect data about you.

- **No tracking, no analytics, no ads, no accounts.**
- **No telemetry.** PixelBuddy sends nothing automatically, including crash reports. Crash reports stay on the phone
  until you choose to share them yourself from the settings. In the Google Play version, Google's Play Billing Library
  may send Google diagnostics once you open the coffee page (see [Buy me a coffee](#buy-me-a-coffee-optional)).
- **Data stays on the device.** Settings, favorites (with the names of shortcuts apps added to home, e.g. a chat's),
  hidden apps, your app groups, the names you give apps, the apps you
  chose a wait for, your time limits, focus mode's apps and schedules, the pixel world's choices (with the pixel pet's
  color and name) and icon styles are
  stored in the app's private storage. Android's backup may include the settings and the pictures you chose as app icons
  (not caches) if you have device backup turned on. The settings hold your weather place and your cartridges' Wi-Fi
  names and places, so they go to the cloud only end-to-end encrypted: not from a phone without a screen lock. A
  transfer to a new phone works either way. The counts behind the most used apps in the search, the skies of the
  week in skies and the pixel pet's small finds are never backed up or exported (see below).
- **Suggested app groups** come from the category each app declares about itself (or the store that installed it
  gave it), which Android tells a launcher along with the app. It is read on the phone, never stored or sent, and
  needs no permission. A suggestion becomes a group only when you tap it.
- **Pictures you choose as app icons** come from the system photo picker, which needs no permission and shows
  PixelBuddy only the picture you pick. A small copy (256 × 256) is kept in the app's private storage and
  deleted when you reset that icon or remove the app.
- **Your own background picture** (Settings → Sky & wallpaper) comes from the same photo picker, without a
  permission. A copy of at most 2400 pixels on its longer side is kept in the app's private storage, and only the one
  in use: choosing another or going back to the sky deletes it. It stays on this phone: not in Android's backup, not
  in exported settings, never sent anywhere. Only a cartridge you export on its own (see Cartridges) takes the picture
  it uses along, as part of its look, and one you share only if you tick your own pictures. Its other choices (darker, retro) are settings like the others.
- **The phone's wallpaper** as home's background (Settings → Sky & wallpaper, off until chosen) is shown by Android
  behind home's window. PixelBuddy doesn't read, copy or store it; while it is on, the sky is never set as the home
  screen's wallpaper.
- **Icon packs** (Settings → App icons): PixelBuddy sees which apps on the phone are icon packs for other launchers
  (they answer ADW Launcher's or Nova's theme intent) and reads their icons and their list of which app gets which
  icon, on the phone, only when an icon pack is chosen or opened to pick from. Only the chosen pack's name is stored
  in the settings; an icon picked for one app is kept like a picture you chose (see above).
- **Exported settings** (Settings → Back up & move) go only where you save them with the system file picker. The
  file holds all settings, including your weather place and your cartridges with the Wi-Fi names and places you gave
  them, and the pictures you chose as app icons; not which of those Wi-Fis or places the phone was last at. Importing a file replaces your settings only after you confirm.
- **Google Drive** (Settings → Back up & move, when the Drive app is installed) is that same file picker, so
  PixelBuddy gets no access to your Drive or Google account: the Drive app stores the file you save there. To open
  the picker in Drive next time, PixelBuddy remembers on the phone where the last file in Drive was (not backed up
  or exported).

## Network access

PixelBuddy's only network traffic is the **optional weather** feature. It is off until you turn it on. When it is
off, PixelBuddy makes no network requests at all. Google Play version: once you open the coffee page, Google's Play
Billing Library talks to Google Play and may send Google diagnostics (see [Buy me a coffee](#buy-me-a-coffee-optional)).

When weather is on, PixelBuddy talks only to [Open-Meteo](https://open-meteo.com/) over HTTPS:

| You chose | What is sent |
|---|---|
| City search | The city name you type, to find the place, and your phone's language, for the place names |
| Fixed: a city | The city's coordinates, to get the forecast |
| Fixed: where you are now | Where the phone was when you saved it, rounded to about 10 km. It is read once, when you tap the button, and kept in the settings as that rounded place; it doesn't follow you |
| Dynamic location | Your coarse location, rounded to about 10 km, read as the weather refreshes while home is on screen |

Nothing else is sent: no device identifiers, no app list, no account. The requests name the app only
(`User-Agent: PixelBuddy`), without its version or your phone's model. Like any server, Open-Meteo sees your phone's IP
address with each request; its terms say its server logs, which may contain the coordinates asked for, are deleted
after 90 days. Open-Meteo's own privacy policy applies to those requests: <https://open-meteo.com/en/terms>.

The **moving sky** (Settings → Pixel world, off by default) makes no requests of its own: its rain, snow,
lightning, fog and rainbow come from the weather report already on the phone while the weather is on, and it works out
the moon's phase and the season from the date. The report before the last one is kept in memory only, to tell when the
rain stopped.

The **last weather report** is kept in one small file in the app's private storage (`weather.json`, never backed up
or exported), so the weather shows at once after a restart or offline: the temperature, the weather and when and for
which place it was fetched (that place's coordinates, rounded to about 10 km). It is deleted when you turn the weather
off, and when you choose another place or location mode.

**Web search** in the search (Settings → Search on home, on by default) makes no request either: only when you tap
"Search the web for …" (or press Enter with no matching app; an app found only by forgiving a typo doesn't count) is
the text you typed handed to your phone's web search app, or else your browser. That app's own privacy policy applies.

**Searching the map, the Play Store, YouTube or Spotify** in the search (Settings → Search on home, each on by default
and offered only while an app for it is installed) works the same way: only when you tap "Search the map for …" (or
the Play Store, YouTube or Spotify line) is the text you typed handed to that app, or else to its website in your
browser. Whether one is installed is told from the list of apps on home, and for the map from whether any app opens
map links (`geo:`), which Android lets PixelBuddy ask without a permission. That app's own privacy policy applies.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Weather requests only |
| `ACCESS_COARSE_LOCATION` | Only if you choose a dynamic location for weather, or save a fixed place where you are now; asked when you choose it. Also asked together with precise location below, as Android wants |
| `ACCESS_FINE_LOCATION` | Only if you add a Wi-Fi or a place to a cartridge: Android tells an app the Wi-Fi's name only with precise location, and approximate location is too rough for a place. Asked when you add one, used only then and while home is on screen, never in the background (PixelBuddy never asks for background location) |
| `REQUEST_DELETE_PACKAGES` | Lets you start an uninstall from the long-press menu (Android asks you to confirm) |
| `SET_WALLPAPER` | Lets you set the launcher gradient as wallpaper |
| `SET_WALLPAPER_HINTS` | Tells Android the wallpaper is exactly the screen's size, so it isn't scaled and blurred |
| `EXPAND_STATUS_BAR` | Swipe down on home opens the notification shade |
| `com.android.alarm.permission.SET_ALARM` | Opens the clock app at its alarms or its timers, when you tap the clock on home or use a gesture set to it: many clock apps guard these pages with it. PixelBuddy never sets an alarm or a timer. Android grants it without asking |
| `READ_CALENDAR` | Only if you turn on the next calendar event; asked when you turn it on |
| `READ_CONTACTS` | Only if you turn on contacts in the search; asked when you turn it on |
| `PACKAGE_USAGE_STATS` | Only if you turn on time limits or let the pixel world react to your day; you allow "usage access" for PixelBuddy yourself in Android's settings |
| `NFC` | Cartridge tags: puts a cartridge in when you hold the phone to one of its tags, and writes a tag on the cartridge's *Write NFC tag* page (see [Cartridges](#cartridges-optional)). Android grants it without asking; phones without NFC don't offer tags |
| `com.android.vending.BILLING` | Google Play version only: buying a coffee through Google Play (see below) |
| `ACCESS_NETWORK_STATE` | Follows which Wi-Fi the phone is on, only while home is on screen and a cartridge has a Wi-Fi (see [Cartridges](#cartridges-optional)). In the Google Play version, Google's Play Billing Library uses it too (see below) |
| `ACCESS_WIFI_STATE` | Android 10 and 11 only: reads the name of the Wi-Fi the phone is on, for the same cartridges; newer Android versions don't need it |

Android also lists `io.github.nobuddyorg.pixelbuddy.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. It comes with the
AndroidX library and is PixelBuddy's own permission: it keeps PixelBuddy's internal messages to itself, and no other
app can hold it.

The lock service, the notification access and the usage access below are not permissions Android asks about. Android
gives them only in its own settings. Before PixelBuddy opens those settings, it says what the access can read and what
PixelBuddy does with it, and asks you to agree. Only "Agree and open settings" opens them; "No, thanks", Back or a tap
outside opens nothing, and you can be asked again from the same button. Precise location for a cartridge's Wi-Fi or
place is a permission Android asks about itself, but PixelBuddy asks the same way first: only "Agree and continue"
leads to Android's question.

### Lock service (optional accessibility service)

Android lets an app lock the screen only through an accessibility service (Device Admin would turn off fingerprint
and face unlock), and so it does with opening the power menu or the recent apps and taking a screenshot. If you set a gesture or the
floating button to "Lock screen", "Power menu", "Screenshot" or "Recent apps", PixelBuddy explains this and you can turn on its
**PixelBuddy lock** service in Android's accessibility settings. It is off unless you turn it on.

- Before Android's accessibility settings open, PixelBuddy shows what the service does and asks you to agree. If you
  don't, nothing is opened and the service stays off.
- It does four things, each only when you use the gesture or the button you set to it on home: lock the screen, open
  Android's power menu, show Android's recent apps, and have Android take a screenshot. PixelBuddy doesn't learn which
  apps the recent apps show.
- Android takes and keeps the screenshot, as if you had pressed the phone's buttons. PixelBuddy doesn't get it.
- It subscribes to no accessibility events and can't retrieve window content, so it can't see the screen, what
  you type or other apps.
- It sends nothing anywhere and stores nothing.
- It turns itself off as soon as no gesture needs it any more, in none of your cartridges either. You can
  also turn it off in the accessibility settings at any time.

### Notification access (optional)

The notification dots and the media controls (Settings → Notifications & media) need Android's notification access,
which lets an app read every notification and see which media plays. It is off unless you turn one of them on and
then grant the access in Android's settings.

- Before Android's notification access opens, PixelBuddy says what the access can read and what it is used for, and
  asks you to agree: when you turn the dots or the media controls on without it, and from "Allow notification access".
  If you don't, nothing is opened: a feature you were turning on is off again, and from the button nothing changes.
- PixelBuddy uses it to show a dot on the icons of apps with notifications and, in an app's long-press menu, the
  newest one's title and text, which you can open or dismiss. It also notes whether Android shows a notification as
  silent, to leave those out if you choose.
- With media controls on, home shows the playing track (title, artist, album art) while home is visible and sends
  play/pause/skip to that player when you tap them. Like Android's own media controls, it shows only players that
  have a media notification; with only the media controls on, nothing else of any notification is read.
- With the pixel world's *Notifications add clouds* (Settings → Pixel world), home also counts the notifications that
  have a dot, only while the dots are on, to add clouds to the sky; only the number is used and it isn't kept.
- Notifications and track details are held in memory only while they are shown (and a track you swiped aside, while
  it is hidden): never stored, logged, put into crash reports or sent anywhere.
- When you turn both off, PixelBuddy lets go of the access (it disconnects). You can also revoke it in Android's
  settings at any time; then nothing is shown.
- While one of them is on, PixelBuddy asks Android whether the access is granted, only while home or the settings
  are on screen, to tell you when it's missing. If it is granted but not connected while the dots are on, home and
  the settings ask Android to connect it again; if it still isn't connected after 5 seconds, PixelBuddy switches its
  own notification listener off and on, which makes Android connect it anew. That happens at most once each time
  home or the settings come on screen, never in the background.

### Widget (optional)

You can put one app widget with your favorites (Settings → Widget). The widget is drawn by its own app, which
decides what it shows and whether it uses the network; PixelBuddy only gives it its place on home and doesn't see
its content. Android asks you before PixelBuddy may show a widget, unless you allowed it before.

### Calendar (optional)

The next event under the date (Settings → Next event) reads your phone's calendar. It is off until you turn it on,
and Android asks you for the calendar permission at that moment.

- PixelBuddy reads the events of today and tomorrow from the calendars you choose, only while home is visible.
- Nothing is stored, logged or sent; the event's title and time are only on screen.
- Tapping the event opens it in your calendar app.

### Last used app (optional)

To show the last used app on home (Settings → Clock & typography), PixelBuddy keeps which app you started last,
one app only, on the phone, and only while that option is on: turning it off deletes it. It isn't backed up, exported
or sent anywhere.

### Pixel pet (optional)

Settings → Pixel world → *Show the pixel pet* puts a small pixel pet on home, next to the search. It is off until you
turn it on, and the pixel world's one switch hides it too. It needs no permission.

- Its mood comes from the time and the battery, read only while home is visible, the same way as the clock and the
  HP bar. While the pixel world reacts to your day, it also follows the sky's clouds (see
  [Usage access](#usage-access-optional)); the pet reads nothing more of its own.
- With *Angry when shaken* (on while the pet is), PixelBuddy reads the phone's motion sensor (accelerometer, no
  permission) only while home shows the pet, to tell when the phone is shaken. The readings are used at once and
  never kept, logged or sent.
- Its color, name, position and size are kept with the other settings, so they are in Android's backup and in exported settings like
  them. It keeps no history, counts nothing and sends nothing; only its small finds, if you choose them, are kept (see
  below).
- **Small finds** (off by default, offered while the usage stats are there, working while the sky reacts to your day):
  from 6:00, the first time home shows the pet each morning, PixelBuddy reads the phone's use of the night before
  (22:00 to 6:00, see [Usage access](#usage-access-optional)) once, on the spot, to tell whether it was calm (less than
  20 minutes in apps). After a calm night, on most mornings but not every one, a small thing lies next to the pet until
  you tap it; then it goes on the pet's shelf in its settings. Rare ones come after a night of the full moon or while
  the weather (if on) shows snow. What is kept is only the names of the kinds found, the one waiting and the date of the
  last morning looked at: no times, no unlocks, no app names, no dates of finds and no counts. It is in its own small
  file in the app's private storage, on this phone only: not in Android's backup, not in exported settings or
  cartridges, never sent. Turning finds off only hides the shelf; clearing PixelBuddy's storage or uninstalling it
  deletes it.
- **Dizzy after a busy phone** (off by default, offered while the usage stats are there, working while the sky reacts
  to your day): after a long while on the phone (20 minutes or more in apps within half an hour, or from 10 minutes to an hour as
  you set it), the pet is dizzy
  and wobbles, the busier the more. It uses the
  same read the sky already makes and nothing more: nothing is read for it, kept, counted or sent, and it gets better
  by itself, bit by bit, once the phone is put down.

### Most used apps in the search (on by default, can be turned off)

Before you type, the search shows your most used apps (Settings → Search on home → "Most used apps"). This needs no
permission and no usage access.

- **What is kept:** for each app opened from PixelBuddy (home, the list, the search, a gesture, an app's shortcut or the
  notification in its menu), a score and the time it was last opened. Each opening adds 1 and the score halves every
  week, so apps you stopped using fade out. At most 50 apps; apps opened elsewhere (a notification in Android's shade,
  another home app) aren't counted, nor ones focus mode kept shut or whose wait you canceled.
- **Where:** in its own small file in the app's private storage, on this phone only: not in Android's backup, not in
  exported settings, never sent anywhere.
- **Why:** only to list those apps, most used first, when the search opens.
- **Deleting it:** turn "Most used apps" off; the counts are deleted at once and the search lists every app again.
  An uninstalled app's count goes with it. Clearing PixelBuddy's storage or uninstalling it deletes them too.

### Wait before opening (optional)

The wait before chosen apps open (long-press an app → "Wait before opening", or Settings → Wait before opening)
needs no permission. PixelBuddy keeps which apps you chose and the wait's length with the other settings; the wait
doesn't record when you open apps or for how long (only the most used apps count openings, see above), and it is only
a screen in PixelBuddy before it starts the app. While the pixel world reacts to your day, home keeps in memory only
when you last let an app go at the wait, so the sky clears a little for 15 minutes; it is gone when PixelBuddy
closes.

### Usage access (optional)

Time limits (Settings → Time limits) and the pixel world's *Reacts to your day* (Settings → Pixel world) need
Android's usage access, which lets an app see when and how long apps were used. It is off unless you turn one of them
on and then allow the access in Android's settings.

- Before Android's usage access opens, PixelBuddy says what the access can read and what it is used for, and asks you
  to agree: when you turn time limits or *Reacts to your day* on without it, and from "Allow usage access". If you
  don't, nothing is opened: a feature you were turning on is off again, and from the button nothing changes.
- Home reads today's time (since midnight, in the phone's time zone) of the apps you gave a limit, only while home is
  visible. The Time limits page reads today's time of all your apps while it is open, so you can choose limits.
- With *Reacts to your day*, home reads when apps other than PixelBuddy were open and when the phone was unlocked,
  since midnight or in the last three hours, when it becomes visible and every five minutes while it stays visible.
  It turns that into the sky's clouds, stars and storm cloud, and the pixel pet's mood, on the spot and forgets it; no
  app names are kept. If you choose *Notifications add clouds*, it also counts the notifications that have a dot (only
  while the dots are on); their content isn't read for this.
- With *Details on tap* (Settings → Pixel world, off by default), a tap on empty sky on home shows *Your day*: today's
  time in apps, the last hour, the unlocks and your daily goal. These are the numbers of that same read: nothing more is
  read for them, and they are only on screen while the panel is open.
- Nothing of it is logged, backed up, exported or sent, and nothing is stored unless you choose *Week in skies* (see
  below; the pet's *Small finds* keep only what was found, see [Pixel pet](#pixel-pet-optional)); the times are only on screen, and the pixel world shows no numbers unless you choose *Details on tap*. Your
  limits and the pixel world's choices are settings like the others (in Android's backup and in exports).
- PixelBuddy can't give the access back by itself. With time limits and *Reacts to your day* off (or the whole pixel
  world off) it reads nothing, and you can revoke the access in Android's settings at any time (the Time limits page
  opens them).
- A launcher can only ask before an app opens from home. It can't stop an app that is already open, or one opened from
  a notification, another app or the recent apps. Apps in a work profile can't get a limit: Android keeps their usage
  apart.

### Week in skies (optional)

*Week in skies* (Settings → Pixel world, off by default, offered while the sky reacts to your day) shows the last seven
days as seven small pixel skies, one per day, with no numbers.

- **What is kept:** for each day, how many of home's reads (see above) found a clear sky, a few clouds, a cloudy or an
  overcast one, and whether the evening's last read (from 18:00) was starry. No times in apps, no unlocks, no app
  names. Only the last seven days are kept; older ones are deleted the next time PixelBuddy runs. A day you didn't
  look at home has nothing and shows an empty frame.
- **Where:** in its own small file in the app's private storage, on this phone only: not in Android's backup, not in
  exported settings or cartridges, never sent anywhere.
- **Sharing:** "Share as picture" hands Android's share sheet a PNG of the seven skies, with only the weekdays' first
  letters under them: no numbers, no app names, no dates. It is written to PixelBuddy's cache and only the app you pick
  may read it; it leaves the phone only if you send it on there.
- **Deleting it:** turn *Week in skies*, *Reacts to your day* or the whole pixel world off; the days are deleted at
  once. Clearing PixelBuddy's storage or uninstalling it deletes them too.

### Focus mode (optional)

Focus mode (Settings → Focus mode) needs no permission. The apps it pauses, how they behave, your schedules and when a
focus started by hand ends are kept with the other settings, so they are backed up and exported like them (an import
neither starts nor ends a focus). Nothing is sent, and nothing runs in the background: no alarm, no service. Home
checks the time while you look at it, and PixelBuddy doesn't record which apps you tried to open.

### Cartridges (optional)

Cartridges (Settings → Cartridges) are saved setups you put in from the slot under the date. They are kept with the
other settings, so they are in Android's backup and in exported settings like them, with the names of the Wi-Fi
networks and the places you add to them. A cartridge can also go in by itself: when you hold the phone to one of its
NFC tags, when the phone joins one of its Wi-Fi networks, or when it arrives at its place. None of these happens until
you set it up for a cartridge. A Wi-Fi and a place both need precise location, asked once for both.

**Cartridge files.** A cartridge's page, or the cartridges page for all of them, exports cartridges as a file of their
own, saved only where you choose with the system file picker. The file holds what they change, with the pictures they
use (their own app icons and background picture), but never their NFC tags' number, Wi-Fi names or places, nor a
weather place saved where the phone was. Importing one adds its cartridges next to yours without their triggers, so you
set those up again on the new phone.

**Sharing a cartridge.** "Share cartridge" on a cartridge's page hands it as a file to the app you pick in Android's
share sheet, such as a chat, mail or Quick Share, and to nobody else: there is no PixelBuddy server, and the file is
readable only by the app you pick. Before that, a list shows what goes along: the look, icon style, gestures, pixel
world, pet and what home shows are ticked; your favorites, hidden apps, groups, focus mode, time limits and your own
pictures and app names are personal and left out unless you tick them. Never in it: the cartridge's NFC tags, Wi-Fi
and places, your weather place, which calendars you show, and whether the search finds contacts (PixelBuddy keeps no
contacts). The file waits in the app's cache until the next share replaces it, or until the settings open more than an
hour later and delete it. A cartridge someone shares with you shows a preview first and is added only when you choose "Add", next
to yours; apps you don't have are left out, and what they left out stays as you have it.

**NFC tags.** A cartridge can be written to an NFC tag, such as a sticker on the desk, so holding the phone to it puts
the cartridge in.

- **What a tag holds:** the cartridge's random number (16 characters, made on the phone) and PixelBuddy's app name, so
  Android knows which app it is for. Not the cartridge's name or what it holds, nothing about you or your phone.
  Another phone held to it learns only that: PixelBuddy there says it doesn't know the tag, and a phone without
  PixelBuddy may open PixelBuddy's Google Play page.
- **Writing** happens only while a cartridge's *Write NFC tag* page is open: a tag you hold to the phone then gets the
  cartridge's number in place of what it held. PixelBuddy never locks a tag. With the cartridge it keeps only that a
  tag was written.
- **Reading:** Android hands PixelBuddy only its own tags, while the phone is unlocked, and only Android's NFC service
  can start PixelBuddy for them. PixelBuddy puts that cartridge in and shows a short note. It doesn't record when or
  where a tag was held, and nothing runs in the background.

**Wi-Fi.** A cartridge goes in when the phone joins one of its Wi-Fi networks:

- **Adding a Wi-Fi:** "Add the Wi-Fi you're on" reads the name of the Wi-Fi the phone is on, once. Android tells an app
  that name only with precise location, so PixelBuddy asks for it at that moment, and before Android's question it
  says what it reads and why. If you say no, or allow only approximate location, nothing is read and the cartridge's
  page shows how to allow it later.
- **While home is on screen,** and only while a cartridge has a Wi-Fi, PixelBuddy follows which Wi-Fi the phone is on
  (Android's network callback), to put that cartridge in or take it out. When home is out of sight it lets go: no
  background location, no service, no alarm, and it never scans for networks.
- **What is kept:** only the Wi-Fi names you added, and which cartridge's Wi-Fi the phone was on when home last looked
  (the cartridge, not the Wi-Fi's name), so that only a change acts. An import keeps this phone's own. Which networks
  you were on, when, or where you are is never stored.
- **Where you are:** never read for a Wi-Fi. Precise location is only what Android asks for before it tells the Wi-Fi's
  name. Android may still list this as location use in its privacy dashboard, as the Wi-Fi's name counts as location
  information there.
- Nothing is logged or sent anywhere.
- **Stopping it:** remove the Wi-Fi from the cartridge, or delete the cartridge; with no Wi-Fi in any cartridge,
  nothing is followed. You can take precise location back in Android's settings at any time; then the Wi-Fi changes
  nothing.

**Places.** A cartridge goes in when the phone arrives at its place; where a Wi-Fi and a place both apply, the Wi-Fi
goes first:

- **Saving a place:** "Use where you are now" asks Android once where the phone is (a new fix within 10 seconds, or
  else where Android last saw it in the past 5 minutes). Precise location is asked the same way as for a Wi-Fi, and
  only once for both. Only the point you save is kept, rounded to 4 decimals (about 11 m), with the radius you choose
  (100 m to 1 km). There is no map, and nothing is looked up anywhere.
- **As home comes on screen,** and only while a cartridge has a place, PixelBuddy looks once where the phone is: where
  Android last saw it, if that was in the past 5 minutes and accurate enough, or else one new fix, at most one every 10
  minutes. That position is compared on the phone with your saved places and then dropped. Arriving or leaving while
  home was out of sight counts the next time you look at it: no background location, no geofencing, no Google Play
  services, no location updates.
- **What is kept:** only the places you added, and which cartridge's place the phone was at when home last looked (the
  cartridge, not a position), so that only a change acts. An import keeps this phone's own. Where you were, or when, is
  never stored.
- **Where you are:** read only for places, as above. Android may list this as location use in its privacy dashboard,
  and may briefly show its location indicator while a new fix is taken.
- Nothing is logged or sent anywhere.
- **Stopping it:** remove the place from the cartridge, or delete the cartridge; with no place in any cartridge, where
  the phone is is never read. You can take precise location back in Android's settings at any time; then places
  change nothing.

### Contacts in the search (optional)

Settings → Search on home → "Contacts in the search" lets the search find contacts by name. It is off until you turn
it on, and Android asks you for the contacts permission at that moment.

- PixelBuddy asks the phone's contacts for names matching what you type, only while the search is open.
- Nothing is stored, logged or sent; the names are only on screen.
- Tapping a contact opens it in your contacts app.

The search's shortcuts and settings pages come from the phone itself (the apps' shortcuts, Android's settings
screens) and need no permission. The search on PixelBuddy's own settings page only looks through the names of its
settings, on the phone.

## Buy me a coffee (optional)

Settings → About → *Buy me a coffee* is a small donation to the developer. It unlocks nothing.

- **GitHub version:** opens the developer's Buy Me a Coffee page in your browser. The app sends nothing; Buy Me a
  Coffee's own privacy policy applies to what you do there.
- **Google Play version:** sells the coffee through Google Play. It contains Google's Play Billing Library, which is
  set up only when you open the coffee page, or after a purchase that is not settled yet (see below), and then talks
  to the Google Play Store app on your phone. Google Play
  handles the payment under Google's privacy policy (<https://policies.google.com/privacy>). The library comes with
  Google's own logging component, so it may also send Google diagnostics about the purchase flow, under the same
  policy; PixelBuddy adds nothing to them. PixelBuddy only learns which coffees are on sale and whether a purchase went
  through, to say thank you, and keeps none of it. Only while a coffee is not settled yet (its payment still pending,
  or Google Play hasn't confirmed it), the app keeps a marker that one is open, nothing about the purchase itself: then
  each time home comes to the front it asks Google Play to settle it, so it isn't refunded, and deletes the marker
  once that is done.

## Keeping and deleting data

- PixelBuddy has no server and no accounts. The developer receives no data from the app, so there is nothing to ask
  the developer to delete. For the Google Play version, Google Play gives the developer its usual reports (such as
  install counts, crash statistics and the coffees sold) under Google's privacy policy.
- Everything PixelBuddy stores is in its private app storage on your phone, which other apps can't read. It stays
  there until you clear it (Android's Settings → Apps → PixelBuddy → Storage → Clear storage) or uninstall
  PixelBuddy. A copy in Android's device backup follows your Google account's backup settings.
- Weather requests go to Open-Meteo over HTTPS only.

## Contact

PixelBuddy doesn't take outside issues (see [Contributing](README.md#contributing)). Questions or problems about
privacy can be sent privately as described in [SECURITY.md](SECURITY.md), or to the developer email on PixelBuddy's
Google Play page.

Who is behind PixelBuddy is in the [legal notice](https://nobuddy.org/about) on nobuddy.org; in the app, Settings →
About → *Legal notice* opens it.
