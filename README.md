# trasbd-android-lib

Code shared by my Android apps, starting with
[RingBridge](https://github.com/trasbd/SmartHealthRing).

| Package (`com.trasbd.lib`) | What it has |
| --- | --- |
| top level | Loggers: `ILogger`, `FileLogger`, `CompositeLogger`, and `LogFile` |
| `uiLogger` | A logger that shows its lines on screen, in `LogConsole` |
| `permission` | Models for checking and requesting Bluetooth and Health Connect permissions |
| `healthconnect` | The error thrown when saving to Health Connect fails |
| `ui` | `TrasbdTheme`, `PermissionCard`, `StatusRow` and `BatteryRow` |
| `utilities` | Small helpers for coroutines and `Context` |

Each app keeps its own name, logo and permission lists.

## Use it in an app

This is a module, not a full project, so it only builds inside an app. The app needs Android 14
(`minSdk` 34) or newer.

1. In the folder that has the app's `settings.gradle.kts`, add it as a Git submodule:

   ```sh
   git submodule add https://github.com/trasbd/trasbd-android-lib.git trasbd-lib
   ```

2. In `settings.gradle.kts`, add `include(":trasbd-lib")`.
3. In `app/build.gradle.kts`, add `implementation(project(":trasbd-lib"))`.
4. Add the `android-library` plugin to `gradle/libs.versions.toml`, and to the top
   `build.gradle.kts` with `apply false`.

The library uses the app's `gradle/libs.versions.toml`, so that file must have these names:

- **Plugins:** `android-library`, `kotlin-android`, `kotlin-compose`
- **Libraries:** `androidx-core-ktx`, `androidx-lifecycle-runtime-ktx`,
  `androidx-activity-compose`, `androidx-compose-bom`, `androidx-compose-ui`,
  `androidx-compose-material3`, `androidx-connect-client-v120alpha02`

## Change it

Edit it from inside either app. Then commit and push in the `trasbd-lib` folder first, and commit
the app second. The app's commit records which version of the library it uses, so other apps keep
their version until you update them.

## License

[MIT](LICENSE)
