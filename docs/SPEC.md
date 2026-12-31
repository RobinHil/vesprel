# Vesprel specification

Status: v1 specified, v2 and v3 sketched. Date: 2026-12-31.
Decisions are referenced as D001, D002... and live in `DECISIONS.md`. The look
of every screen is in `DESIGN.md` and `design/`.

## 1. Overview

Vesprel is a personal Android app that shows the YouTube mobile website full
screen, without ads and without any browser bar, signed in to the user's Google
account. It hosts m.youtube.com in GeckoView, the engine of Firefox, with the
uBlock Origin extension.

Two priorities settle any trade-off, in this order:

1. Robustness: when two options compete, take the more solid one, even if it
   costs an extra tap.
2. Minimal maintenance: little code, few dependencies, stable APIs.

## 2. Users and goals

One user, Robin, on one phone: a Pixel 8 on the latest official Android
(Android 17, API 37, in December 2026). Others may read the public repository,
but the app is neither designed nor supported for them.

Goals:

- Watch YouTube without ads, with subscriptions, recommendations and history.
- Feel like a real app: no address, link or browser strip above the page.
- Update the app from inside the app, with one button and Android's own
  confirmation.
- Do nothing more, month to month, than review dependency update PRs.

## 3. Scope

### In scope for v1

- m.youtube.com full screen, with system bars in the color of YouTube's page.
- uBlock Origin installed at first launch, kept up to date, with an on/off
  switch.
- Google sign-in, done once on the web page inside Vesprel.
- Opening youtube.com and youtu.be links with Vesprel.
- App updates from the releases of the public GitHub repository.
- A small settings screen, opened by a long press on the app icon.
- Light and dark themes, English and French, both following the phone.

### Out of scope for v1

- Playback in the background or with the screen off (v2).
- A small floating player (v2).
- Downloads (v3).
- Casting to a TV (later).
- Any background work, including background update checks.
- Silent installation of updates.
- Reusing the sign-in of the browser or of the YouTube app: Android isolates
  the data of each app.
- An in-app choice of theme or language.
- Google Play distribution.

## 4. User flows

Screen numbers refer to the mockups listed in section 6. The behavior of each
component and the exact texts are in `DESIGN.md`.

### F1. First launch

1. The user opens Vesprel. The start screen (1) shows the logo.
2. The app installs uBlock Origin from Mozilla and shows screen 2.
3. If it fails, screen 3 offers "Try again". YouTube does not open until uBlock
   Origin is installed.
4. On success, screen 4 offers to open YouTube links with Vesprel. "Open
   settings" leads to the Android page for this; "Later" skips it. This screen
   is shown only once.
5. m.youtube.com opens.

Outcome: uBlock Origin is installed and enabled before the first YouTube page
loads.

### F2. Sign in

1. The user taps the sign-in button of the YouTube page.
2. Google's sign-in pages open in the same view, still without a browser bar.
   The phone's password manager offers the login saved for the website, and
   holds the passkey if Google asks for one (D022).
3. YouTube reloads, signed in.

Outcome: subscriptions, recommendations and history are those of the account,
and the session survives an app restart and an app update.

### F3. Watch a video

1. The user picks a video. It plays without ads.
2. The full screen button of the player hides the system bars, and the update
   strip if there is one (7).
3. Leaving full screen brings back the page and the bars.

Links to other sites, such as those in a video description, open in the phone's
browser (D020).

Outcome: no ad before or during the video, nothing drawn over it.

### F4. Open a YouTube link from another app

1. The user taps a youtube.com or youtu.be link in another app.
2. Vesprel opens that page, whether or not it was already running.

Outcome: the linked page is displayed. This needs the user to have enabled the
links in Android settings, because the domains are not ours to verify.

### F5. Page does not load

1. A page fails to load, for example without a connection.
2. Screen 6 replaces the page, with "Try again".

Outcome: one generic message for every load failure, and a retry that loads the
same page.

### F6. Update the app

1. At launch, the app reads the latest GitHub release. If it is newer than the
   installed version, a strip appears above the page (8). The strip pushes the
   page down and never covers it.
2. "Update" downloads the APK, with progress and "Cancel" (10).
3. The app checks the file (section 5.4), then Android asks for confirmation.
   The first time, Android also asks to allow Vesprel to install apps.
4. The user confirms. Android replaces the app. If the user declines, the strip
   goes back to "Update available".

Variants:

- The strip is closed: it does not come back for that version, a short message
  says where the update went (9), and the update stays in the settings. A newer
  version shows the strip again.
- Download, check or installation fails: the strip says so and offers "Try
  again" (11). Closing it hides it until the next launch. The installed version
  stays usable.
- The check for a new release fails: nothing is shown.

Outcome: the new version runs and the sign-in is kept. No failure in this flow
ever blocks the app.

### F7. Settings

1. A long press on the app icon shows "Settings" (12).
2. The settings screen (13, 14) has three rows: the "Block ads" switch, the
   update status, and a link to the Android settings for YouTube links.
3. Updating from there returns to the page, with the download strip.

Outcome: turning the switch off disables uBlock Origin and reloads the page, so
YouTube shows its ads; turning it on does the reverse. The choice survives a
restart.

### F8. Keep uBlock Origin up to date

At launch, the app asks GeckoView to update uBlock Origin. The user sees
nothing, and a failure changes nothing: the installed version keeps working.
uBlock Origin refreshes its own filter lists.

## 5. Architecture and data

### 5.1 Components

```mermaid
flowchart LR
  subgraph Phone
    MA[Main activity: message screens, update strip, GeckoView]
    SA[Settings screen]
    BL[Blocker: install, update, enable, disable]
    UP[Updater: check, download, verify]
    GV[GeckoView runtime and session]
    UB[uBlock Origin]
    PR[(Preferences)]
    AK[Install step]
  end
  YT[m.youtube.com and accounts.google.com]
  AMO[addons.mozilla.org]
  GH[Public GitHub releases]
  OS[Android package installer]
  MA --> GV
  MA --> BL
  MA --> UP
  SA --> BL
  SA --> UP
  BL --> GV
  GV --> UB
  GV --> YT
  GV --> AMO
  UP --> GH
  UP --> PR
  MA --> PR
  UP --> AK
  AK --> OS
```

- The app has one web session and no tabs.
- "Single activity" (D001) is about the web page. Whether the settings screen
  is a second small activity or a view of the main one is left to the
  implementation; it must be reachable from the static app shortcut.
- GeckoView stores the web session, cookies and extensions in the app's private
  data. Vesprel never reads or handles Google credentials.

### 5.2 First launch

```mermaid
sequenceDiagram
  actor U as User
  participant A as Vesprel
  participant G as GeckoView
  participant M as addons.mozilla.org
  U->>A: opens the app
  A->>G: list installed extensions
  G-->>A: uBlock Origin missing
  A->>G: install the signed uBlock Origin
  G->>M: download
  M-->>G: signed package
  G->>A: install prompt (permissions)
  A-->>G: accept, for uBlock Origin only
  G-->>A: installed
  A->>U: YouTube links screen, once
  A->>G: load m.youtube.com
```

GeckoView notes, read in its documentation and in the Firefox release branch on
2026-12-31:

- `WebExtensionController.install()` accepts only extensions signed by Mozilla,
  keeps them across restarts, and asks the app through the prompt delegate.
  Mozilla's address for the latest signed package is
  https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi
  (it served version 1.78.2, 4.7 MB, on 2026-12-31). The delegate
  accepts the extension `uBlock0@raymondhill.net` and nothing else.
- `update()` checks addons.mozilla.org when called; GeckoView does not update
  extensions by itself. If a new version needs more permissions, the update
  prompt is called: accept it for uBlock Origin.
- `disable()` and `enable()` take a source; use `EnableSource.USER`.

### 5.3 Data model

No database of our own. Extension state (installed, version, enabled) always
comes from GeckoView, never from a copy.

```mermaid
classDiagram
  class Preferences {
    String dismissedVersion
    boolean linksScreenShown
  }
  class Release {
    String version
    String apkUrl
    String sha256Url
  }
  class UpdateState {
    <<in memory>>
    None
    Available
    Downloading
    Installing
    Failed
  }
  UpdateState --> Release
  Preferences ..> Release : hides the strip for one version
```

The downloaded APK goes to the app's cache and is deleted after use.

### 5.4 Checks before installing an update

All of them must pass, otherwise the update is reported as failed:

- the file is complete and its SHA-256 matches the one published with the
  release;
- its package name is Vesprel's and its version code is higher than the
  installed one;
- its signing certificate is the one of the installed app.

Android itself also refuses an update signed with another key, and keeps the
installed version when an installation fails.

### 5.5 Build and release

- GitHub Actions builds, tests and signs the APK, and publishes a GitHub
  release holding the APK and its SHA-256.
- The signing key lives in the secrets of the `release` environment of GitHub,
  which only `v*` tags reach, never in the repository.
- Renovate opens the dependency update PRs, GeckoView included (about one per
  month). It proposes a GeckoView version at once, and most others once they are
  three days old (exceptions in D024).
- Once a dependency PR is merged, a new release must need no other manual work
  from Robin than, at most, one deliberate action to publish.

## 6. Interfaces

### Screens

The numbers are those of the files in `design/`.

| No. | Screen | Shown |
| --- | --- | --- |
| 1 | Launch | While the app starts |
| 2 | Installing the ad blocker | First launch |
| 3 | The ad blocker could not be installed | First launch, on failure |
| 4 | Open YouTube links with Vesprel | Once, after the installation |
| 5 | YouTube | Everyday use |
| 6 | The page does not load | On a load failure |
| 7 | Full screen video | From the player |
| 8 | Update available | Strip above the page |
| 9 | Strip closed | Short message over the page |
| 10 | Downloading | Strip above the page |
| 11 | Update failed | Strip above the page |
| 12 | Long press on the icon | App shortcut "Settings" |
| 13 | Settings, update available | From 12 |
| 14 | Settings, blocker off | From 12 |

Screens 2, 3, 4 and 6 share one layout. Android's own dialogs (permission to
install apps, confirmation of an update) are not ours and are not drawn.

### Entry points

- Launcher icon, and its static "Settings" shortcut.
- `ACTION_VIEW` links on youtube.com, www.youtube.com, m.youtube.com and
  youtu.be, in http or https, always loaded over https. YouTube's `/redirect`
  page is not taken: it leads to other sites.

### Pages shown in Vesprel

A page loaded in the view, or asked for in a new window, stays in Vesprel only
when its whole host name is one of these, over http or https, with no user name
and the usual port (D020):

- youtube.com, www.youtube.com, m.youtube.com and youtu.be;
- accounts.youtube.com and consent.youtube.com;
- myaccount.google.com and gds.google.com;
- `accounts.` and `consent.` followed by google.com or one of Google's country
  domains (the list of https://www.google.com/supported_domains, copied in the
  code);
- the same domains, bare or with `www.`, and ipv4.google.com and
  ipv6.google.com, for the paths under `/accounts/` and `/sorry/` only.

Every other http or https page opens in the phone's browser, and the page in
Vesprel stays as it was. YouTube's `/redirect` page is skipped: the browser gets
the address of its `q` parameter. Frames and resources inside a page are not
concerned. Other schemes never leave Vesprel.

### Network

| Service | Used for | Authentication |
| --- | --- | --- |
| m.youtube.com and Google sign-in pages | The content, in GeckoView | The user's web session |
| addons.mozilla.org | Installing and updating uBlock Origin, by GeckoView | None |
| GitHub releases API and downloads | App updates | None, the repository is public |

uBlock Origin also downloads its own filter lists.

## 7. Non-functional requirements

- Lightness: no background work in v1, one update check per launch, no UI
  library. GeckoView is a complete browser engine: the release APK of 0.1.0
  measures 107 MB (107,458,186 bytes), with the native libraries compressed
  (D023).
- Robustness: a failure of GitHub or of an update check never prevents watching
  YouTube. After the first launch, a failure of addons.mozilla.org does not
  either.
- Security: keep GeckoView current, since it is a browser engine. No secret in
  the repository or in the APK. No GitHub token.
- Privacy: Vesprel adds no analytics, no crash reporting and no server.
- Display: edge to edge. Android 15 and later ignore `setStatusBarColor`, so
  the app paints its background behind the system bars.
- Languages: English and French for every string, following the phone, with
  Android's per-app language supported.
- Accessibility: see `DESIGN.md`.
- Maintenance: every new dependency, custom script or workaround must be
  justified against section 1 and announced as added upkeep.

## 8. Verification

"Unit" means an automated test in CI. "Device" means a manual check on the
Pixel 8: ads, Google sign-in and the Android installer depend on live services
and cannot be tested reliably in CI.

| Flow | Unit | Device |
| --- | --- | --- |
| F1 | Screen for each state: missing, installing, failed, installed. The links screen shows once. | Fresh install with network: YouTube opens with uBlock Origin enabled. In airplane mode: screen 3, then success after a retry. |
| F2 | The page takes part in autofill. The passkey permissions are declared. | The password manager offers the login on Google's page, and a passkey signs in. Sign in, force stop, reopen: still signed in. Same after an app update. |
| F3 | Strip hidden in full screen. Which addresses stay in the app and which go to the browser. | Play 10 videos from different channels, signed in: no ad. Enter and leave full screen. Tap an external link in a description: the phone's browser opens. |
| F4 | Accepted and refused links | Tap a youtube.com and a youtu.be link in another app, with Vesprel closed, then open. |
| F5 | A load error leads to screen 6, and retry loads the same page | Airplane mode, then retry. |
| F6 | Version comparison, dismissed version, and each check of section 5.4 with a wrong hash, package, version and certificate | Update from one published release to the next. Cancel a download. Refuse Android's confirmation. |
| F7 | Rows for each state | Switch off: ads are back. Restart: still off. Switch on: no ads. |
| F8 | A failed update is ignored | Start from an older signed uBlock Origin, relaunch, read the new version. |
| Theme, languages | Every string exists in both languages | Each screen in light and dark, English and French, against `design/`. |

## 9. Risks and open questions

### Risks tested in milestone 1

No recent proof was found that these work together, so they were tested first.
The whole project depends on the first three.

| Risk | If it fails |
| --- | --- |
| R1. Google refuses sign-in inside GeckoView, as it does in Android's WebView | Stop and go back to Robin: the approach itself is in question. |
| R2. uBlock Origin does not block ads on m.youtube.com in GeckoView | Stop and go back to Robin. |
| R3. The signed uBlock Origin cannot be installed at first launch, or updated with `update()` | Go back to Robin. Bundling it in the APK is the known alternative, rejected in D003 for its upkeep. |
| R4. The app cannot update itself from a public GitHub release | Installing the APK by hand from GitHub remains possible. Go back to Robin. |
| R5. A disabled uBlock Origin does not stay disabled after a restart | Store the choice in the preferences and apply it before the first page loads. |

Do not work around R1 or R2 (for example by faking the browser identity)
without Robin's agreement: it would add upkeep.

### Milestone 1 results

All checks were made on the Pixel 8 with GeckoView 162.0.20261218144139.

| Risk | Result | Date | Also tested with | Issue |
| --- | --- | --- | --- | --- |
| R1 | Pass | 2026-12-31 | Android 17 (CP4A.261205.008.B2), debug build of 74cdf11 | [#5](https://github.com/RobinHil/vesprel/issues/5) |
| R2 | Pass | 2026-12-31 | Android 17 (API 37), debug build, uBlock Origin 1.78.2 | [#9](https://github.com/RobinHil/vesprel/issues/9) |
| R3 | Pass | 2026-12-31 | Android 17; installation: released Vesprel 0.1.0; update: separate test build, uBlock Origin 1.77.4 to 1.78.2 | [#8](https://github.com/RobinHil/vesprel/issues/8) |
| R4 | Pass | 2026-12-31 | Android 17 (CP4A.261205.008.B2), Vesprel 0.1.0 to 0.1.1, both released | [#15](https://github.com/RobinHil/vesprel/issues/15) |
| R5 | Pass | 2026-12-31 | Android 17, separate test build | [#8](https://github.com/RobinHil/vesprel/issues/8) |

What was seen, and how far each check goes:

- R1: Google accepts the sign-in with a password, without refusing the browser.
  Still signed in after a force stop and after a restart of the phone. The
  password manager offered no autofill and the passkey was unusable: followed
  in [#39](https://github.com/RobinHil/vesprel/issues/39).
- R2: with "Block ads" on, no ad before or during the videos; with it off, ads
  are back. No sponsored entry noticed on the home page or in the search
  results with "Block ads" on, from memory, not a dedicated check.
- R3: in airplane mode, at the first start of the released app, the failure
  screen appeared, and once the network was back "Try again" opened YouTube.
  Over adb, 1.77.4 was installed, then `update()` brought 1.78.2, read in the
  log at the next launch.
- R4: the release workflow published 0.1.0 with its APK and SHA-256, signed
  with the release certificate, and it installed from the browser. The app
  updated itself to 0.1.1 (1001) over that installation, keeping the sign-in
  and uBlock Origin. With Android's confirmation declined first, 0.1.0 still
  worked and the update was still offered. Developer verification: enforced
  since 2026-09-30 in Brazil, Indonesia, Singapore and Thailand, announced
  worldwide for 2027 without a date for France
  ([guides](https://developer.android.com/developer-verification/guides)); both
  installations worked on this phone. Follow-up in
  [#35](https://github.com/RobinHil/vesprel/issues/35).
- R5: "Block ads" off and on both survive a force stop, so the fallback above
  is not needed.

### Lasting risks

- YouTube can change its ads or detect blockers at any time. The fix then comes
  from uBlock Origin and its lists, not from Vesprel.
- A release whose updater is broken cannot repair itself. Rescue: install the
  next APK by hand from GitHub, over the installed app.
- Losing the signing key ends updates: the app would have to be uninstalled,
  and the sign-in done again.
- Google extends Android developer verification worldwide from January 2027, in
  steps. An unregistered app will then need a special setting to be installed.
  See D010.
- The repository is public and could be the target of a removal request. The
  installed app would keep working, without updates. v3 raises this risk.

### Open questions

None for v1.

- v3: which approach for downloads, and does the repository stay public?

## 10. Milestones

### v1: base app

- **M1, walking skeleton (D014).** A signed app, published by GitHub
  Actions, that installs uBlock Origin and shows m.youtube.com. It answers R1
  to R5 in this order: Google sign-in; installation, update and switch of
  uBlock Origin; ad blocking; self-update from one real release to the next.
  Plain screens are enough. Also measure the APK size. Done when each risk has
  a written result, checked on the Pixel 8.
- **M2, core.** All flows and screens of this document, in both themes and both
  languages.
- **M3, polish and release.** Section 8 fully checked on the Pixel 8, sober
  README, first stable release.

### v2: background playback

- Media playback foreground service with notification and controls, using
  AndroidX Media3 (`MediaSessionService`).
- Bridge between GeckoView's media session (title, artwork, state, position,
  commands) and a Media3 `SimpleBasePlayer`.
- Small extension of our own, bundled in the APK, that keeps YouTube from
  pausing the video when the page is hidden.
- The GeckoView session stays active during playback, with the screen off.
- Added upkeep, to accept knowingly: that extension depends on YouTube's
  behavior and can break when it changes. The rest uses stable APIs.
- Last step, once background playback works: a small floating player, as in the
  YouTube app. Swiping down on the video shrinks it, and the user browses
  YouTube while it plays. Another gesture or a button is fine if the swipe is
  not possible. The approach is undefined.

### v3: downloads

- Download a video to watch it offline, with a minimal list in the app: play
  and delete. Access to the files is not needed.
- The approach is undefined and will be chosen at that time. Handing the video
  over to YTDLnis was rejected (D013).
- To review before starting: the public exposure of the repository, and Jetpack
  Compose for the list (D002). Downloading without YouTube Premium breaks
  YouTube's terms of service.

### Later: cast to a TV

- Play a video on a TV, and build a queue of videos to watch there.
- The approach, its upkeep and its place among the versions are undefined. To
  check first: what GeckoView and m.youtube.com offer for casting.
