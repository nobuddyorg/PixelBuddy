# Google Play: listing and forms

What PixelBuddy's Google Play page and Play Console's forms need (#75), for maintainers. Releases themselves are in
[RELEASING.md](RELEASING.md). Answers marked *assumption* rest on no Google guidance found; check them against the
form's own help when you fill it in.

## Status

- The internal testing track runs since v0.1.1; PixelBuddy installs from Google Play on the S24.
- Uploads stay manual: each release run keeps the signed App Bundle as the artifact `play-bundle-vX.Y.Z`
  ([RELEASING.md](RELEASING.md), step 6).
- Production needs a closed test first (see [Closed test, then production](#closed-test-then-production)). Until it is
  live, the README's *Install* section keeps pointing to GitHub Releases.

## Store listing

Play Console → Grow users → Store presence → Main store listing, for en-US (default) and de-DE.

- **Texts:** copy them from [`fastlane/metadata/android/`](../fastlane/metadata/android) (`title.txt`,
  `short_description.txt`, `full_description.txt` per language). The layout is fastlane's, which fastlane `supply`,
  F-Droid and IzzyOnDroid read too, so an automatic upload can reuse it later. CI checks Play's limits
  (`scripts/check-listing.py`): title 30 characters, short description 80, full description 4000, and no emoji or
  symbols such as ☕ in the title and short description. The texts follow the README's feature list: when a feature is
  added there, add it here too. They name no other apps or brands, and never link to Buy Me a Coffee (see
  [The coffee](#the-coffee-76)).
- **Category:** Personalization. **Website:** <https://github.com/nobuddyorg/PixelBuddy>. **Email:** the developer's.
- **Phone screenshots (4 to 8):** run Actions → *README screenshots* on a branch and download the artifact
  `play-screenshots`: the full-size captures (1080 × 2340), without alpha, as Play needs them.
- **App icon, 512 × 512, 32-bit PNG:** the adaptive icon, `ic_launcher_foreground` on dark brown (`#2D2410`), with the
  foreground's middle 72 of its 108 dp filling the square. For example, export `ic_launcher-playstore.png` from Android
  Studio's Image Asset wizard (don't commit the resources it regenerates).
- **Feature graphic, 1024 × 500, no alpha:** the sky and clock from a full-size home screenshot, e.g.
  `magick home.png -crop 1080x527+0+150 -resize 1024x500! -alpha off -define png:color-type=2 feature-graphic.png`
  (adjust the crop by eye).
- de-DE uses the en-US graphics (*assumption*: Play shows the default language's graphics where a language has none).

## Privacy policy

URL: <https://github.com/nobuddyorg/PixelBuddy/blob/main/PRIVACY.md>. Play wants it public, not a PDF, titled as a
privacy policy, with the developer, a contact and how data is kept and deleted, and linked in the app: Settings →
About → *Privacy policy* opens it. The developer named there (NoBuddy) must match the developer name on the Play page.

## App content

- **Ads:** no.
- **App access:** everything works without special access or an account.
- **Content rating (IARC):** a utility; no violence, no user-generated content, no sharing of location with others;
  digital purchases yes (the coffees). Expected: Everyone, PEGI 3, USK 0.
- **Target audience:** 13 and older (13–15, 16–17, 18+). Not made for children, so the Families policy doesn't apply.
- **News, government, financial, health:** none.
- **Advertising ID:** not used. Check that the merged `playRelease` manifest has no
  `com.google.android.gms.permission.AD_ID`.

## Data safety

| Data | Answer | Why |
|---|---|---|
| Approximate location | Collected, optional, processed ephemerally, for app functionality; encrypted in transit | Only when the weather uses a dynamic location, or a fixed place saved where the phone is: rounded coordinates (about 10 km) go to Open-Meteo for the forecast. A city chosen by name sends that city's coordinates instead |
| Shared | No | Open-Meteo only answers the request for a feature the user turned on (the conservative answer is "shared, app functionality": the owner's choice) |
| Precise location, Wi-Fi names, places (cartridges, #102) | Not collected | Read on the phone only: the name of the Wi-Fi the phone is on, and, for a cartridge with a place, where the phone is, when the user adds a Wi-Fi or a place and while home is on screen, to put that cartridge in. Where the phone is, is compared on the phone with the saved places and dropped. The names and places the user adds stay in the settings on the phone (and in the user's own exports); nothing is sent |
| Installed apps, app usage (time limits, the pixel world), notifications and media, calendar events, contacts, photos picked as icons, settings (also cartridges and the random ids their NFC tags hold), crash logs | Not collected | They stay on the phone. Notifications, today's app usage (for the pixel world also the unlocks) and calendar events are read only while shown and never stored or sent (the opt-in week in skies keeps only a cloud level per day for seven days, on the phone, #199; the pet's opt-in finds keep only the kinds found, on the phone, #200); a crash log leaves the phone only when the user shares it |
| Purchases (coffees) | Not collected by PixelBuddy | Google Play handles the payment; PixelBuddy keeps and sends nothing. *Assumption*: Google publishes no Data safety guidance for the Play Billing Library. It comes with Google's logging component (`com.google.android.datatransport`, which can schedule its own uploads once the coffee page has set the library up), so check Google's current guidance for the library before you answer |
| Account deletion | Not needed | No accounts |

## Accessibility API declaration

Policy → App content → Accessibility API. PixelBuddy isn't an accessibility tool. Its lock service is for app
functionality: it locks the screen, opens Android's power menu or recent apps, or has Android take a screenshot, each with
`performGlobalAction` and only when the user uses a gesture or the floating button on home that they set to it (#16,
#382). Android lets an app do that no other way without turning off fingerprint and face unlock. It gets no
accessibility events and can't read window content (`app/src/main/res/xml/lock_service.xml`: no
`accessibilityEventTypes`, `canRetrieveWindowContent="false"`), collects and shares no data, and turns itself off when no
gesture needs it. It starts nothing by itself: one gesture, one action, as the user chose.

Play also wants a prominent disclosure with explicit consent in the app, and a video of it
([Google's rules](https://support.google.com/googleplay/android-developer/answer/10964491)). The disclosure is the
question "Turn on PixelBuddy lock?": it shows as soon as such an action is chosen, before Android's accessibility settings
open. Only "Agree and open settings" opens them; "No, thanks", Back or a tap outside open nothing.

In the form, *usage* is only "App functionality", and *collects or shares personal or sensitive data* is "No". Until it
is filled in, Play Console refuses every release, test releases too ("permissions that have not been declared").

**Video,** at most 3 minutes: run Actions → *Declaration video* and download the artifact `declaration-video`. It has
the steps below on the emulator, explained in English next to the picture. Watch it, upload it to YouTube as *Unlisted*
and paste the link. The steps, to record them on a phone instead, with the floating button on and its tap set to "Power
menu":

1. Open PixelBuddy (home).
2. Long-press empty space to open the settings, then Gestures.
3. Tap "Double tap on empty space", then "Lock screen". The question shows; scroll slowly through all of it.
4. Tap "► No, thanks": nothing opens, and the page still offers to turn the service on.
5. Tap "► Turn on in accessibility settings": the question shows again.
6. Tap "► Agree and open settings". Android's accessibility settings open: Installed apps → PixelBuddy lock → on →
   allow.
7. Back in PixelBuddy, the page says "On".
8. Home → tap the round button: Android's power menu opens. Back.
9. Double tap empty space: the screen locks.

**If the declaration is refused:** the service goes into the `github` flavor again and the Play build passes no
`screenLock`, so its settings don't offer these actions. The commit "Bring the lock service back to the Google Play build
(#382)" shows what moves.

## Precise location (cartridges, #102)

PixelBuddy asks for `ACCESS_FINE_LOCATION` (with `ACCESS_COARSE_LOCATION`, as Android 12+ wants) only when a Wi-Fi or
a place is added to a cartridge: Android tells an app the Wi-Fi's name only with precise location, and approximate
location can be kilometers off, too rough for a place. It is used only then and while home is on screen (the Wi-Fi
while it shows, where the phone is once as it comes on screen); `ACCESS_BACKGROUND_LOCATION` is never requested
(`MainActivityTest` pins that).

- **Declaration:** needed. Google asks it of
  [every app with `ACCESS_FINE_LOCATION`](https://support.google.com/googleplay/android-developer/answer/17033915):
  the form opens in December 2026 and is mandatory from January 27, 2027. Play Console → Policy → App content →
  Sensitive app permissions; on December 25, 2026 it didn't ask yet, neither for this nor for the contacts.
  PixelBuddy's answers:
  - *Which features:* "Area specific actions" for places and "Other" for the Wi-Fi. "PixelBuddy is a home screen app.
    Users can save setups of their home screen (cartridges) and optionally give each a place or a Wi-Fi network. When
    the home screen comes on screen at that place or on that Wi-Fi, the matching setup is put in. Off by default. Used
    only while the home screen is visible, never in the background. The location is compared on the device and
    dropped; it is never sent."
  - *Why coarse location or the location button isn't enough:* "Approximate location can be off by kilometers, so it
    can't tell home from work. Android gives an app the name of the connected Wi-Fi only with precise location. The
    location button gives access for one tap, but the setup has to change by itself each time the home screen opens,
    without a tap."
- **Prominent disclosure:** before Android's permission question, PixelBuddy asks "Allow precise location?": why a
  cartridge's Wi-Fi and place need it, that only the Wi-Fi's name and, for a place, where the phone is are read (when
  one is added, and while home is on screen), never in the background, that only the Wi-Fi names and places the user
  adds are kept, and that where the phone is is compared on the phone and dropped. Only "Agree and continue" leads to
  Android's question; "No, thanks", Back or a tap outside ask nothing, and the cartridge's page shows how to allow it
  later. It shows from "Add the Wi-Fi you're on", "Use where you are now" and "Allow precise location" (Settings →
  Cartridges → a cartridge → Wi-Fi or Place).
- **Video,** if review asks for one: open a cartridge's page, tap "► Use where you are now", scroll through the
  question, tap "► No, thanks" (nothing is asked), tap the button again, "► Agree and continue", choose "Precise" in
  Android's question; "Within 250 m of the place you saved" appears. Back on home, the cartridge goes in. The same
  works with "► Add the Wi-Fi you're on".

## Contacts (#69)

Google asks a declaration of
[every app that targets Android 17 and has `READ_CONTACTS`](https://support.google.com/googleplay/android-developer/answer/16935362):
Play Console asks for it since September 2026, and it is mandatory from January 27, 2027. Same page as for the location.
PixelBuddy's answers:

- *Use case:* "Other"; Google's list has none for a search. "PixelBuddy is a home screen app with a search for apps,
  shortcuts and settings. If the user turns on 'Contacts in the search' (off by default), contacts whose name matches
  the typed text show among the results, and a tap opens the contact in the contacts app. Only names are read, only
  while the search is in use. Nothing is stored or sent."
- *Why the Contact Picker isn't enough:* "The picker is a separate system screen for choosing contacts to hand to an
  app. Here nothing is handed over: the contacts have to show up while the user types, in the same list as the apps.
  The picker also exists only on Android 17 and newer, and PixelBuddy supports Android 10 and newer."
- **Risk:** *assumption*: Google may refuse it, as searching contacts isn't among its use cases. Then leave the contacts
  search out of the Play build: `app/src/play/AndroidManifest.xml` removes the permission, the settings stop offering
  "Contacts in the search" there, and PRIVACY.md and the listing say so.
- **Video,** if the form asks for one: Settings → Search on home → turn on "Contacts in the search" → Android's question
  → allow; back on home, swipe up, type a name, tap the contact: it opens in the contacts app.

## Notification access and usage access

Each gets the same kind of question before Android's settings open ("Allow notification access?", "Allow usage
access?"): what the access can read, what PixelBuddy uses it for, that it is never stored, logged, sent or shared, and
that only "Agree and open settings" opens Android's page. It shows when the dots, the media controls, the time limits
or the pixel world's "Reacts to your day" are turned on without the access, and from "Allow notification access" /
"Allow usage access". *Assumption*: Play has no declaration form for notification listeners or `PACKAGE_USAGE_STATS`.

## NFC (#102)

Cartridge tags use `NFC`, a normal permission Android grants without asking, and `android.hardware.nfc` is not
required, so phones without NFC still get PixelBuddy. *Assumption*: no Play form or declaration covers it. A tag holds a
cartridge's random id and PixelBuddy's package name, written and read on the phone; nothing is sent.

## The coffee (#76)

PixelBuddy stays free: no premium, nothing to unlock. The coffee (#77) is the only purchase, and it unlocks nothing.

The GitHub version links to Buy Me a Coffee; the Google Play version sells the coffee through Google Play Billing
instead. Google Play's [Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738)
(section 4) doesn't let an app lead users to a payment method other than Google Play's billing, in the app or in the
store listing. A tip is an exception only as a peer-to-peer payment, where all of the money reaches the creator and
nothing digital is given for it
([Payments policy FAQ](https://support.google.com/googleplay/android-developer/answer/10281818)). Buy Me a Coffee and
its payment processor keep fees, so a link isn't safe. That is why the Play version has no Buy Me a Coffee link, and
the store listing must not have one either. Nor may the pages the Play app opens: PRIVACY.md (Settings → About →
*Privacy policy*) names the page without linking to it, and nobuddy.org's About page (*Legal notice*) has no such link.
*Assumption*: the repository page that *Source code* and the listing's website open is a project page, not a way to pay,
though its README and Sponsor button link to Buy Me a Coffee; if review objects, point both to a page without the link.

## Closed test, then production

Personal developer accounts need a closed test with at least 12 testers who stay opted in for 14 days in a row. Then
apply for production access (Play Console → Dashboard). Once production is live: update the README's *Install*
section and its FAQ on "unknown apps" for the Play version, and close #75.
