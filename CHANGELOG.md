# Changelog

All notable changes to Vesprel. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/).

## [0.2.0] - 2026-12-31

### Added

- YouTube links tapped in other apps open in Vesprel, once you have allowed it
  in Android's settings ([#60](https://github.com/RobinHil/vesprel/pull/60)).

### Changed

- Links to other sites open in the phone's browser. Only YouTube and Google's
  sign-in pages stay in Vesprel
  ([#61](https://github.com/RobinHil/vesprel/pull/61)).
- The start screen shows the logo at the same size in both themes, also when
  another app opens Vesprel
  ([#59](https://github.com/RobinHil/vesprel/pull/59)).

### Security

- Android's phone-to-phone transfer no longer copies the app's data, including
  your signed-in session
  ([#57](https://github.com/RobinHil/vesprel/pull/57)).

## [0.1.1] - 2026-12-31

### Changed

- No change to the app: published to check the update from 0.1.0
  ([#15](https://github.com/RobinHil/vesprel/issues/15)).

## [0.1.0] - 2026-12-31

### Added

- YouTube's mobile site, without a browser bar, with system bars matching the
  page ([#37](https://github.com/RobinHil/vesprel/pull/37),
  [#41](https://github.com/RobinHil/vesprel/pull/41)).
- uBlock Origin, installed before the first page loads and updated at launch,
  with a switch in the settings to turn it off
  ([#43](https://github.com/RobinHil/vesprel/pull/43),
  [#45](https://github.com/RobinHil/vesprel/pull/45)).
- Google sign-in, with the phone's password manager and passkeys
  ([#42](https://github.com/RobinHil/vesprel/pull/42)).
- The back gesture goes back through the pages
  ([#48](https://github.com/RobinHil/vesprel/pull/48)).
- Updates from inside the app: a notice when a newer release is out, then a
  download that is verified and installed with Android's confirmation
  ([#50](https://github.com/RobinHil/vesprel/pull/50),
  [#53](https://github.com/RobinHil/vesprel/pull/53),
  [#55](https://github.com/RobinHil/vesprel/pull/55)).

[0.2.0]: https://github.com/RobinHil/vesprel/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/RobinHil/vesprel/releases/tag/v0.1.1
[0.1.0]: https://github.com/RobinHil/vesprel/releases/tag/v0.1.0
