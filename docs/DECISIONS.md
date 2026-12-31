# Decisions

Every entry was validated by Robin. Propose any change, and wait for Robin's
agreement before applying it.

Guiding criterion for all of them: robustness first, then minimal maintenance.
An extra tap is fine if it makes things more solid.

## D001: Kotlin and GeckoView showing m.youtube.com

- Date: 2026-12-30, status: accepted
- Context: YouTube without ads, signed in to a Google account, full screen and
  without a browser bar, with as little maintenance as possible.
- Decision: a Kotlin app with a single web activity, showing m.youtube.com in
  GeckoView, the engine of Firefox as an Android library.
- Alternatives: Android WebView (Google blocks account sign-in there, and ad
  blocking would be ours to maintain); a native client on NewPipeExtractor (too
  much work, no Google account, breaks when YouTube changes); Brave as an
  installed web app (keeps a top bar and YouTube's color); ReVanced or Morphe
  (patching again at each update); NewPipe, LibreTube, Grayjay (other
  interface, no Google account); a blocking DNS (ads come from the same domains
  as the videos).
- Consequences: the app carries a whole browser engine, so it is heavy (about
  100 MB expected, to measure). GeckoView needs an update about once a month,
  for security. Google sign-in and ad blocking in GeckoView are unproven and
  must be tested first.

## D002: Classic Android views

- Date: 2026-12-30, status: accepted
- Context: v1 is one web page and a few very simple screens.
- Decision: classic Android views, no Jetpack Compose and no other UI library.
- Alternatives: Compose from the start (its updates to follow through v1 and v2
  for a list that only comes in v3).
- Consequences: fewer dependencies. Compose can live next to views, so it can
  be reconsidered for v3 without rewriting anything.

## D003: uBlock Origin installed at first launch

- Date: 2026-12-30, status: accepted
- Context: the first plan bundled uBlock Origin in the APK, so each of its
  versions meant a PR and a release.
- Decision: install the version signed by Mozilla at first launch, and update
  it by calling GeckoView's `update()`. YouTube does not open until the first
  installation has succeeded.
- Alternatives: bundling it in the APK (more upkeep).
- Consequences: no uBlock Origin PR to review. The first launch depends on
  addons.mozilla.org. GeckoView does not update extensions by itself: the app
  has to ask, at launch.

## D004: Ad blocking can be turned off

- Date: 2026-12-31, status: accepted
- Context: Robin wants to be able to disable uBlock Origin.
- Decision: a "Block ads" switch in the settings disables or enables the
  extension, then reloads the page.
- Alternatives: none discussed.
- Consequences: a deliberate choice of the user, separate from the first launch
  rule of D003. It must survive a restart (to check in milestone 1).

## D005: Public GitHub repository, MIT license

- Date: 2026-12-30, status: accepted
- Context: in-app updates from a private repository need a GitHub token on the
  phone.
- Decision: a public repository under the MIT license, so no token at all.
- Alternatives: a private repository with a read-only token (something to
  create, paste and possibly lose).
- Consequences: the code, its history and the GitHub account are visible to
  all. The name and logo have no link with YouTube, and the README stays sober.
  Dependencies keep their own licenses: GeckoView is under MPL 2.0, which must
  be mentioned with the published APK. Public exposure is reviewed before v3.

## D006: Update built into the app, confirmed by the user

- Date: 2026-12-30, status: accepted
- Context: Robin does not want another app to install and maintain, and prefers
  a solid update to an automatic one.
- Decision: at launch, the app looks for a newer GitHub release and offers an
  "Update" button. It checks the APK, then Android asks for its standard
  confirmation. A failure never blocks the app.
- Alternatives: Obtainium (an extra app to keep up to date); silent
  installation (unstable across Android versions); a private test track on
  Google Play (paid account, likely refusal); installing by hand each time
  (kept as the rescue path).
- Consequences: some code of our own to maintain, on stable APIs. A release
  with a broken updater has to be replaced by hand.

## D007: Where the update goes once the strip is closed

- Date: 2026-12-31, status: accepted
- Context: Robin wants the closed strip to stay closed, with the update still
  reachable, and nothing on top of YouTube.
- Decision: closing the strip hides it for that version only. The update stays
  in a small settings screen, opened by a long press on the app icon.
- Alternatives: a button or menu over the YouTube page (breaks the "real app"
  feel).
- Consequences: the shortcut is not obvious, so a short message tells where the
  update went.

## D008: Theme and languages follow the phone

- Date: 2026-12-31, status: accepted
- Context: Robin asked for a dark theme, and for English in addition to French.
- Decision: light and dark themes, English and French, both following the
  phone, with no setting in the app.
- Alternatives: French only (first proposal, replaced); a manual choice (one
  more setting to maintain).
- Consequences: every string is written in two languages.

## D009: Nothing in the background in v1

- Date: 2026-12-31, status: accepted
- Context: the app must be as light as possible.
- Decision: no background work in v1. Updates are checked at launch only.
- Alternatives: scheduled checks.
- Consequences: an update is only seen when the app is opened. v2 will add a
  service, only for playback.

## D010: Android developer verification must stay free

- Date: 2026-12-30, status: accepted
- Context: Google extends developer verification worldwide from January 2027,
  in steps. Unregistered apps will need a special setting to be installed or
  updated.
- Decision: any route is fine as long as it is free. Two exist today: a
  "limited distribution" developer account (no fee, no government ID, up to 50
  authorized devices), or the advanced setting of Android that allows
  unregistered apps.
- Alternatives: the full developer account (25 USD).
- Consequences: Robin does this step, not the code. The limited account is
  recommended. Check Google's current rules before the first release:
  https://developer.android.com/developer-verification/guides

## D011: Name and logo

- Date: 2026-12-31, status: accepted
- Context: a public repository needs a name and a logo unrelated to YouTube.
- Decision: Vesprel, which evokes the evening and calm. The logo is a V with a
  star, in a night blue palette (`assets/brand/`).
- Alternatives: Noctiel (also free); Ondelo (used by an app on Google Play);
  two other logos, a bird in teal and a setting sun in peach and plum.
- Consequences: on 2026-12-31 the name was free on Google Play, the App Store,
  F-Droid, npm and PyPI, and no GitHub repository had it. `logo-mono.svg`
  serves the themed icon and any notification. Both original files came with an
  invisible signature saying they were made with Claude.
- Update (2026-12-31): the V and the star moved, at Robin's request, by -0.3
  and +4.3 units of the 108 grid, so that the smallest circle around them is
  centered on the ground. Shapes, sizes and colors are unchanged. The signature
  covered the exact content of each file, so editing the drawing invalidated it
  and it was removed from both.

## D012: Automated dependency updates and releases

- Date: 2026-12-30, status: accepted
- Context: Robin's part should be limited to approving update PRs.
- Decision: Renovate opens the dependency PRs. GitHub Actions builds and signs
  the APK and publishes the release.
- Alternatives: Dependabot (considered equivalent in the first plan).
- Consequences: the signing key goes in GitHub secrets, with a backup kept
  somewhere safe by Robin. Renovate has to be allowed on the repository and
  must know Mozilla's Maven repository, maven.mozilla.org, where GeckoView is
  published.

## D013: Downloads stay in the roadmap, approach undefined

- Date: 2026-12-30, status: accepted
- Context: v3 is about downloading videos to watch them offline.
- Decision: do not hand videos over to YTDLnis. Keep v3 in the roadmap and
  choose the approach when it starts.
- Alternatives: YTDLnis (rejected by Robin); embedding a download engine such
  as youtubedl-android (discussed, not chosen: heavy upkeep).
- Consequences: nothing in v1 or v2 prepares for downloads.

## D014: Milestone 1 proves the risky parts first

- Date: 2026-12-31, status: accepted
- Context: Google sign-in, uBlock Origin in GeckoView and self-update are
  unproven, and the project depends on them.
- Decision: milestone 1 only answers these questions, in the order of
  `SPEC.md` section 10, before any polished screen.
- Alternatives: building the screens first.
- Consequences: if sign-in or ad blocking fails, the project stops before much
  work is spent.

## D015: Ackpine for the installation step

- Date: 2026-12-30, status: accepted
- Context: talking to Android's package installer is the delicate part of an
  in-app update.
- Decision: use Ackpine for that step only. The release check, the download and
  the file checks are a small amount of our own code.
- Alternatives: githubAppUpdate (only opens the link of the APK); Android's
  installer API directly (no dependency, more delicate code of our own).
- Consequences: one more dependency to follow, still before its 1.0. Set the
  confirmation to `IMMEDIATE`: the default, `DEFERRED`, goes through a
  notification. Leave `requireUserAction` at true.

## D016: Only the Pixel 8 is targeted

- Date: 2026-12-30, status: accepted
- Context: the app has one user and one phone.
- Decision: minimum and target version Android 17 (API 37), and arm64-v8a only.
- Alternatives: supporting older versions and other processors (bigger APK,
  more cases to test).
- Consequences: a smaller APK and a single case to test. The app will not
  install on an older phone, nor on an x86 emulator.

## D017: Application ID

- Date: 2026-12-31, status: accepted
- Context: the ID identifies the app for Android. Changing it later means a new
  app: reinstall and sign in again.
- Decision: `io.github.robinhil.vesprel`.
- Alternatives: an ID on a domain name (Robin would have to own one).
- Consequences: never change it after the first release. The GitHub account name
  appears in it, as it already does in the repository address.

## D018: Toolchain and versions

- Date: 2026-12-31, status: accepted
- Context: versions were looked up on 2026-12-31. Renovate moves them later.
- Decision:

  | Tool | Version | Source |
  | --- | --- | --- |
  | GeckoView (`geckoview-arm64-v8a`) | 162.0.20261218144139 | maven.mozilla.org; build of Firefox 162 |
  | Android Gradle plugin | 9.5.3 | Android documentation; supports API 37, needs Gradle 9.6.0 or later |
  | Gradle | 9.9.4 | services.gradle.org |
  | Kotlin | 2.4.21 | Maven Central; version used by Firefox 162 |
  | JDK | 21 | Needed by Robolectric for API 37 |
  | Ackpine (`ackpine-core`) | 0.27.0 | Maven Central |
  | JUnit | 4.13.2 | Maven Central |
  | Robolectric | 4.18.1 | Maven Central; supports API 37 |

- Alternatives: Kotlin 2.5.0 (released on 2026-12-22, very recent); Android
  Gradle plugin 9.6 (still listed as a preview).
- Consequences: GeckoView comes from maven.mozilla.org, the Android tools from
  Google's repository, the rest from Maven Central.

## D019: Repository conventions

- Date: 2026-12-30, status: accepted
- Context: the code is written with Claude Code, and other tools may read the
  repository.
- Decision: `AGENTS.md` is the source of truth for agent instructions, and
  `CLAUDE.md` is a symlink to it.
- Alternatives: two separate files (they drift apart).
- Consequences: edit `AGENTS.md` only. After the handoff, the repository is the
  source of truth for the specification too.

## D020: Links to other sites open in the phone's browser

- Date: 2026-12-31, status: accepted
- Context: YouTube pages, video descriptions first, link to other sites.
- Decision: open them in the phone's browser. YouTube and Google sign-in pages
  stay in Vesprel.
- Alternatives: opening them inside Vesprel, which has no address bar or tabs.
- Consequences: Vesprel stays a YouTube app. Google sign-in must not be sent to
  the browser by mistake.

## D021: System bars take the color of YouTube's page

- Date: 2026-12-31, status: accepted
- Context: around the page, the night blue of the app looked like a frame.
- Decision: the bars and the unpainted page are `#FFFFFF` in the light theme
  and `#0F0F0F` in the dark theme, the background of m.youtube.com.
- Alternatives: transparent bars over the page (GeckoView would have to draw
  under them, and YouTube to leave room); bars following the colors of the
  video (a script in the page, more upkeep).
- Consequences: two fixed values to change if YouTube changes its background.
  The theme chosen in YouTube's own settings is not followed: if it differs
  from the phone's, the bars differ from the page.

## D022: Passkeys go through the phone's password manager

- Date: 2026-12-31, status: accepted
- Context: the Google Play services API for browsers serves only those of its
  own list (https://wiki.mozilla.org/Security/Web_Authentication), and rejects
  Vesprel on the phone. Android's Credential Manager lets an app ask for a
  passkey in the name of a website, and leaves the password manager to accept
  that app or not.
- Decision: declare the two Credential Manager permissions that Firefox
  declares, so GeckoView uses Credential Manager. The user adds Vesprel to the
  trusted apps of the password manager, when it asks for it.
- Alternatives: passwords only, no permission; passing for a listed browser
  (ruled out).
- Consequences: a trusted Vesprel can ask for the passkey of any website, as a
  browser can, each use still confirmed on the phone. Trust is tied to the
  application ID and the signing key, so the released app and the debug build
  are trusted separately. No code to maintain.

## D023: Native libraries compressed in the APK

- Date: 2026-12-31, status: accepted
- Context: every update downloads the whole APK, and most of it is GeckoView's
  native libraries. Stored uncompressed, the Android default, they make a
  release APK of 212 MB, about twice the size expected.
- Decision: compress them (`packaging.jniLibs.useLegacyPackaging = true`). The
  release APK measures 107 MB with GeckoView 162.0.20261218144139.
- Alternatives: uncompressed libraries (a smaller installation, a download
  twice as big at each update).
- Consequences: Android extracts the libraries at installation, so the app
  takes about 290 MB on the phone instead of 212 MB. Nothing to maintain.

## D024: Hardening of releases and dependency updates

- Date: 2026-12-31, status: accepted
- Context: a release signs the app that updates itself on the phone, and a
  dependency version may be withdrawn or flagged in the days after it comes out.
- Decision: the signing secrets belong to the GitHub environment `release`,
  which only accepts `v*` tags, and only the release job runs in it. Renovate
  waits 3 days after a release before proposing it. GeckoView is the exception:
  it carries the browser's security fixes, so it is proposed at once, in its own
  PR, outside the weekly schedule. The JDK waits for no age either: Adoptium
  gives no release date.
- Alternatives: signing secrets for the whole repository; the same wait for
  GeckoView (security fixes three days later); raising every update that has no
  release date (`timestamp-optional`), which would also skip the wait when a
  date cannot be read.
- Consequences: the secrets are set on the environment. An update without a
  release date stays under "Pending Status Checks" in the dashboard until the
  date is read or a rule exempts it. Security alerts do not wait (Renovate's
  default).
