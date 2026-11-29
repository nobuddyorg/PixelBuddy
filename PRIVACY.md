# Privacy

PixelBuddy is a launcher. It shows your apps and starts them; it does not collect data about you.

- **No tracking, no analytics, no ads, no accounts.**
- **No telemetry.** Nothing is sent automatically, including crash reports. Crash reports stay on the phone
  until you choose to share them yourself from the settings.
- **Data stays on the device.** Settings, favorites, hidden apps, the names you give apps, the apps you chose a
  pause for, your time limits, focus mode's apps and schedules and icon styles are stored in the app's private
  storage. Android's backup may include the settings and the pictures you chose as app icons (not caches) if you have
  device backup turned on.
- **Pictures you choose as app icons** come from the system photo picker, which needs no permission and shows
  PixelBuddy only the picture you pick. A small copy (256 × 256) is kept in the app's private storage and
  deleted when you reset that icon or remove the app.
- **Exported settings** (Settings → Back up & move) go only where you save them with the system file picker. The
  file holds all settings, including your weather place, and the pictures you chose as app icons. Importing a
  file replaces your settings only after you confirm.
- **Google Drive** (Settings → Back up & move, when the Drive app is installed) is that same file picker, so
  PixelBuddy gets no access to your Drive or Google account: the Drive app stores the file you save there. To open
  the picker in Drive next time, PixelBuddy remembers on the phone where the last file in Drive was (not backed up
  or exported).

## Network access

The only network traffic is the **optional weather** feature. It is off until you turn it on. When it is off,
PixelBuddy makes no network requests at all.

When weather is on, PixelBuddy talks only to [Open-Meteo](https://open-meteo.com/) over HTTPS:

| You chose | What is sent |
|---|---|
| City search | The city name you type, to find the place |
| A city | The city's coordinates, to get the forecast |
| Approximate location | Your coarse location, rounded to about 10 km |

Nothing else is sent: no device identifiers, no app list, no account. Open-Meteo's own privacy policy applies to
those requests: <https://open-meteo.com/en/terms>.

The **moving sky** (Settings → Colours & effects, off by default) makes no requests of its own: its rain, snow,
lightning, fog and rainbow come from the weather report already on the phone while the weather is on, and it works out
the moon's phase and the season from the date. The last report is kept in memory only, to tell when the rain stopped.

**Web search** in the search (Settings → Search on home, on by default) makes no request either: only when you tap
"Search the web for …" (or press Enter with no matching app) is the text you typed handed to your phone's web
search app, or else your browser. That app's own privacy policy applies.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Weather requests only |
| `ACCESS_COARSE_LOCATION` | Only if you choose approximate location for weather; asked when you choose it |
| `REQUEST_DELETE_PACKAGES` | Lets you start an uninstall from the long-press menu (Android asks you to confirm) |
| `SET_WALLPAPER` | Lets you set the launcher gradient as wallpaper |
| `SET_WALLPAPER_HINTS` | Tells Android the wallpaper is exactly the screen's size, so it isn't scaled and blurred |
| `EXPAND_STATUS_BAR` | Swipe down on home opens the notification shade |
| `READ_CALENDAR` | Only if you turn on the next calendar event; asked when you turn it on |
| `READ_CONTACTS` | Only if you turn on contacts in the search; asked when you turn it on |
| `PACKAGE_USAGE_STATS` | Only if you turn on time limits; you allow "usage access" for PixelBuddy yourself in Android's settings |
| `com.android.vending.BILLING` | Google Play version only: buying a coffee through Google Play (see below) |

### Lock service (optional accessibility service)

Android lets an app lock the screen only through an accessibility service (Device Admin would turn off fingerprint
and face unlock). If you set a gesture to "Lock screen", PixelBuddy explains this and you can turn on its
**PixelBuddy lock** service in Android's accessibility settings. It is off unless you turn it on.

- It does one thing: lock the screen when you use the lock gesture on home.
- It subscribes to no accessibility events and can't retrieve window content, so it can't see the screen, what
  you type or other apps.
- It sends nothing anywhere and stores nothing.
- It turns itself off as soon as no gesture locks the screen. You can also turn it off in the accessibility
  settings at any time.

### Notification access (optional)

The notification dots and the media controls (Settings → Notifications & media) need Android's notification access,
which lets an app read every notification and see which media plays. It is off unless you turn one of them on and
then grant the access in Android's settings.

- PixelBuddy uses it to show a dot on the icons of apps with notifications and, in an app's long-press menu, the
  newest one's title and text, which you can open or dismiss. It also notes whether Android shows a notification as
  silent, to leave those out if you choose.
- With media controls on, home shows the playing track (title, artist, album art) while home is visible and sends
  play/pause/skip to that player when you tap them.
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

- PixelBuddy reads the events of the next 24 hours from the calendars you choose, only while home is visible.
- Nothing is stored, logged or sent; the event's title and time are only on screen.
- Tapping the event opens it in your calendar app.

### Last started app (optional)

To show the last started app on home (Settings → Clock & typography), PixelBuddy keeps which app you started last,
one app only, on the phone. It isn't backed up, exported or sent anywhere.

### Pause before opening (optional)

The pause before chosen apps open (long-press an app → "Pause before opening", or Settings → Pause before opening)
needs no permission. PixelBuddy keeps which apps you chose and the pause's length with the other settings; it doesn't
record when you open apps or for how long, and the pause is only a screen in PixelBuddy before it starts the app.

### Usage access (optional)

Time limits (Settings → Time limits) need Android's usage access, which lets an app see when and how long apps were
used. It is off unless you turn time limits on and then allow the access in Android's settings.

- Home reads today's time (since midnight, in the phone's time zone) of the apps you gave a limit, only while home is
  visible. The Time limits page reads today's time of all your apps while it is open, so you can choose limits.
- Nothing is stored, logged or sent; the times are only on screen. Your limits are settings like the others (in
  Android's backup and in exports).
- PixelBuddy can't give the access back by itself. With time limits off it reads nothing, and you can revoke the
  access in Android's settings at any time (the Time limits page opens them).
- A launcher can only ask before an app opens from home. It can't stop an app that is already open, or one opened from
  a notification, another app or the recent apps. Apps in a work profile can't get a limit: Android keeps their usage
  apart.

### Focus mode (optional)

Focus mode (Settings → Focus mode) needs no permission. The apps it pauses, how they behave, your schedules and when a
focus started by hand ends are kept with the other settings, so they are backed up and exported like them (an import
neither starts nor ends a focus). Nothing is sent, and nothing runs in the background: no alarm, no service. Home
checks the time while you look at it, and PixelBuddy doesn't record which apps you tried to open.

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

- **GitHub version:** opens <https://buymeacoffee.com/nobuddy> in your browser. The app sends nothing; Buy Me a
  Coffee's own privacy policy applies to what you do there.
- **Google Play version:** sells the coffee through Google Play. It contains Google's Play Billing Library, which is
  set up only when you open the coffee page and then talks to the Google Play Store app on your phone. Google Play
  handles the payment under Google's privacy policy (<https://policies.google.com/privacy>). PixelBuddy only learns
  which coffees are on sale and whether a purchase went through, to say thank you, and keeps none of it.

## Questions

PixelBuddy doesn't take outside issues (see [Contributing](README.md#contributing)). Privacy or security problems
can be reported privately, see [SECURITY.md](SECURITY.md).
