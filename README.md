<img src="assets/brand/logo.svg" alt="Vesprel logo" width="96">

# Vesprel

A small, calm Android app built on GeckoView. Personal project, made for one
phone (Android 17, arm64-v8a) and not supported elsewhere.

## Development

Prerequisites: JDK 21, the Android command-line tools with `ANDROID_HOME` set
and their license accepted, [just](https://just.systems) and
[lefthook](https://lefthook.dev). The build downloads the rest of the SDK.

```sh
lefthook install   # once, sets up the Git hooks
just dev           # installs the debug build on the connected phone
just check         # everything CI checks
```

The specification, the design and the decisions are in [docs](docs).

## License

[MIT](LICENSE).
