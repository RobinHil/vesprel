# Vesprel design

Written from the validated mockups in `design/` (2026-12-31). Sizes are in dp,
text sizes in sp. The mockups use a 412 x 915 frame, the Pixel 8 in portrait.

## Principles

- YouTube comes first: no address, link or browser strip, and no permanent
  control over or above the page.
- As little interface as possible: a message screen, an update strip and a
  settings screen, built with standard Android views. No Compose, no UI
  library, no bundled font.
- Theme and language follow the phone. There is no in-app setting for either.
- An update problem never prevents watching.

## Mockups

`design/light-fr`, `design/dark-fr` and `design/light-en` hold the same 14
screens, each as a PNG and as a standalone HTML file with exact values.

| File | Screen |
|---|---|
| `01-launch` | Android splash screen: logo on `background` |
| `02-first-launch` | uBlock Origin is being installed |
| `03-install-failed` | uBlock Origin could not be installed |
| `04-open-links` | Offer to open YouTube links, shown once |
| `05-youtube` | The web page between the system bars |
| `06-page-error` | The page does not load |
| `07-full-screen-video` | Full screen video, landscape |
| `08-update-available` | Update strip: available |
| `09-strip-closed` | Message shown after closing the strip |
| `10-update-downloading` | Update strip: downloading |
| `11-update-failed` | Update strip: failed |
| `12-icon-long-press` | App shortcut that opens the settings |
| `13-settings` | Settings, blocker on, update available |
| `14-settings-blocker-off` | Settings, blocker off, no update found |

Where the mockups no longer apply (2026-12-31): the system bars around the
page (`05`, `08` to `11`) are now `bars`, the color of YouTube's page, while
the strip keeps the color drawn, now named `panel`; the V and the star sit
lower in the logo (`01` to `04`, `06`, `12`), see `assets/brand/`.

Not part of the design: gray blocks stand for the YouTube page, whose real
content includes its own header; the clock, battery, camera hole and gesture
handle belong to the phone; the home screen in `12` belongs to the launcher.
Android's install confirmation and its "install unknown apps" permission are
system windows and are not drawn.

## Colors

Define them once in `values/colors.xml` and `values-night/colors.xml`.

| Token | Light | Dark | Use |
|---|---|---|---|
| `bars` | `#FFFFFF` | `#0F0F0F` | System bars around the page, and the page before its first paint |
| `panel` | `#E3E7FA` | `#14182F` | Update strip, settings header and the system bars around the settings |
| `background` | `#F8F9FF` | `#1C2140` | Splash, message screens, settings |
| `text` | `#1B1F3B` | `#E8EAFB` | Titles, icons |
| `text_secondary` | `#4C5272` | `#B9BEDC` | Descriptions, switch when off |
| `accent` | `#3D4BA3` | `#FFC59E` | Filled button, text button, progress, switch when on |
| `on_accent` | `#FFFFFF` | `#3A1D08` | Text on the filled button, thumb of the switch when on |
| `track` | `#C5CCEF` | `#3A4170` | Unfilled part of progress indicators |

The logo keeps its own colors in both themes: ground `#28337A`, V `#E4E8FF`,
star `#FFC59E`. The smallest circle around the V and the star is centered on
the ground. A full screen video sits on `#000000`.

`bars` is the background of m.youtube.com in each theme, so that the page and
the bars look like one surface. It does not follow the colors of the video.

Do not reuse the gray values of the YouTube placeholder, or the home screen
color of `12`.

## Typography

System `sans-serif`, two weights: 400 and 500 (`sans-serif-medium`).

| Role | Size / line height | Weight |
|---|---|---|
| Message screen title | 28 / 36 | 500 |
| Settings header | 22 / 28 | 500 |
| Body text of a message screen | 16 / 24 | 400 |
| Settings row title | 16 / 24 | 500 |
| Strip title | 16 / 22 | 500 |
| Button | 16 | 500 |
| Secondary line | 14 / 20 | 400 |

## Spacing, shape and layout

- Spacing steps: 4, 8, 12, 16, 24, 32.
- Buttons are pills: 48 high, radius 24, 20 of horizontal padding.
- Every touch target is at least 48 x 48.
- No shadow, gradient or divider line.
- Text is left aligned. Only button labels, the spinner and the splash logo
  are centered.
- The app draws edge to edge: paint the color behind the system bars and use
  window insets for their size. Android ignores `setStatusBarColor` for this
  target. The 48 and 24 bars of the mockups are not constants.
- System bars are `bars` around the page, `panel` around the settings, and
  `background` on the splash and message screens. Their icons are dark in the
  light theme and light in the dark theme.
- The window background is `bars`: it shows behind the bars, and Android takes
  the color of the three-button navigation bar from it. A screen with another
  color sets its own window background.

## Components and states

### Launch

The Android splash screen: the logo as a 160 circle on `background`, the same
size in both themes, shown however the app is started.

### Page

Fills the space between the system bars. The page follows the phone's light or
dark theme when YouTube allows it. Before the first paint, show `bars`, so
that nothing flashes between the page and the system bars.

In full screen, the system bars are hidden and nothing from the app is shown.
The video is centered on black, clear of the camera hole. One back gesture
leaves full screen. Bars swiped back over the video have light icons and leave
at the next touch.

### Message screen

One layout for `02`, `03`, `04` and `06`: logo (72), title, text, then an
action area at the bottom.

- Side and bottom margins 32; 32 between logo and title; 16 between title and
  text.
- Logo, title and text are centered vertically as a group above the action
  area, which is 104 high and bottom aligned.
- The action area holds a 40 spinner (stroke 4), one filled button, or a filled
  button with a text button 8 below. Buttons take the full width.

Behavior:

- `02` leads to `03` on failure. "Try again" returns to `02`. YouTube does not
  open until uBlock Origin has been installed once.
- `04` appears once, after the first successful install. Its main button opens
  Android's "Open by default" page for Vesprel.
- `06` covers every page load failure, with or without a network.

### Update strip

One view above the page, in `panel`. It pushes the page down and never covers
it. It is 72 high, with 16 of padding at the start and 4 at the end: title and
secondary line, optional filled button, then a 48 close button with a 24 icon.

| State | Button | Close button | Extra |
|---|---|---|---|
| Hidden (default) | - | - | Also when the check itself fails |
| Available | Update | Hides the strip for this version | Shows `09` |
| Downloading | - | Cancels, back to Available | Progress line, 4 high, under the strip |
| Failed | Try again | Hides the strip until the next launch | - |

After the download and its verification, Android asks for confirmation. If the
user declines, the strip returns to Available. A newer version shows the strip
again even if an older one was hidden.

The message in `09` is a standard Android toast. Android decides its look and
position; the mockup is an approximation.

### Settings

Opened by a long press on the app icon (static app shortcut). The header is 64
high, in `panel`, with a 48 back button. Rows are at least 80 high with 24 of
side padding, 12 of vertical padding and 16 before the control on the right.

1. Block ads: a switch. Changing it turns uBlock Origin on or off and reloads
   the page.
2. Update: a filled button when an update is available, even if the strip was
   hidden. It returns to the page and starts the Downloading state. Otherwise
   the row shows the installed version and has no action.
3. YouTube links: opens the same Android page as `04`.

The switch is 52 x 32 with a 20 thumb. On: filled `accent`, thumb `on_accent`.
Off: 2 outline and thumb in `text_secondary`. A standard Android switch tinted
with these colors is fine; the exact shape does not matter.

Pressed, focused and disabled states are not drawn: keep Android's defaults.

## Copy

French when the phone is in French, English otherwise. Short sentences, no
exclamation mark, no error code. French uses "tu". Say what happened, then what
to do.

| Screen | English | French |
|---|---|---|
| `02` title | Installing the ad blocker | Installation du bloqueur |
| `02` text | Vesprel is downloading uBlock Origin from Mozilla. This happens only once. | Vesprel télécharge uBlock Origin, le bloqueur de pubs, auprès de Mozilla. Cela n'arrive qu'une fois. |
| `03` title | The ad blocker could not be installed | Le bloqueur n'a pas pu être installé |
| `03`, `06` text | Check your Internet connection, then try again. | Vérifie la connexion Internet, puis réessaie. |
| `03`, `06`, `11` button | Try again | Réessayer |
| `04` title | Open YouTube links with Vesprel | Ouvrir les liens YouTube avec Vesprel |
| `04` text | In Android settings, add the youtube.com and youtu.be links to Vesprel. | Dans les réglages Android, ajoute les liens youtube.com et youtu.be à Vesprel. |
| `04` buttons | Open settings / Later | Ouvrir les réglages / Plus tard |
| `06` title | The page does not load | La page ne se charge pas |
| `08`, `13` title | Update available | Mise à jour disponible |
| `08`, `13` line | Version 1.4.0 | Version 1.4.0 |
| `08`, `13` button | Update | Mettre à jour |
| `09` | Update moved to settings: long press the Vesprel icon. | Mise à jour rangée dans les réglages : appui long sur l'icône de Vesprel. |
| `10` | Downloading / 45% | Téléchargement / 45 % |
| `11` | Update failed / Vesprel still works | Mise à jour échouée / Vesprel reste utilisable |
| `12`, `13` | Settings | Réglages |
| `13` row 1 | Block ads / uBlock Origin | Bloquer les pubs / uBlock Origin |
| `14` row 1 | Block ads / Off, YouTube shows its ads | Bloquer les pubs / Désactivé, YouTube affiche ses pubs |
| `14` row 2 | No update found / Version 1.3.0 | Aucune mise à jour trouvée / Version 1.3.0 |
| `13` row 3 | YouTube links / Open them with Vesprel, in Android settings | Liens YouTube / Les ouvrir avec Vesprel, dans les réglages Android |

Version numbers and the percentage are examples.

## Accessibility

- Contrast is at least 6.2:1 for text and 7.7:1 for button labels, in both
  themes.
- Icon buttons have a spoken label: Hide / Masquer (`08`), Cancel / Annuler
  (`10`), Close / Fermer (`11`), Back / Retour (settings).
- Spinner and progress line have a spoken label: Installing / Installation en
  cours, Progress / Progression.
- State is never shown by color alone: the switch also moves and its line
  changes.
- Text follows the phone's font size. Heights are minimums, titles may wrap,
  and message screens scroll if the text no longer fits.
