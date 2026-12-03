# GRIDLOCK

Minimalist score-combo puzzle roguelite for Android (Kotlin). Separate project from the
Firewall app in the repo root; it has its own Gradle build.

## Modules
- `domain/`: the whole game rules engine in pure Kotlin (no Android imports): board, BFS chains,
  scoring, the 24 modifiers, stages, drafts, seeded RNG. Immutable `GameState`; every move returns a new one.
- `sim/`: headless balance simulator. Bots play thousands of seeded runs and print per-stage clear rates.
- `app/`: the Android game (Jetpack Compose). Screens: home, game, draft, result, rules, modifiers, settings.

Rule decisions that the GDD left open are listed in [RULES.md](RULES.md).

## Commands
```
./gradlew :domain:test                       # unit tests
./gradlew :sim:run --args="--runs 2000"                    # balance report, tiers 0 and 4
./gradlew :sim:run --args="--tiers 0,1,2,3,4 --bots lookahead --seed 7"
./gradlew :sim:run --args="--clear 5 --moves 7"            # try a rule variant
./gradlew :sim:run --args="--calibrate 0 --bots lookahead --runs 600 --rounds 8"
./gradlew :sim:run --args="--nodraft"                      # how much do modifiers matter?
```
Bots: `random` (baseline), `greedy` (highest score this turn), `lookahead` (plans one move ahead
with the tiles already in hand and keeps the board tidy). Targets can be overridden with
`--t0 30,65,...` and `--t4 35,110,...`. Results so far are in [RULES.md](RULES.md#balance-simulated).

## Engine API (for the UI)
```kotlin
var s = GameEngine.newRun(seed, ascension = 0)
GameEngine.preview(s, handIndex, pos)       // TurnBreakdown for the touch-down highlight, or null if illegal
s = GameEngine.place(s, handIndex, pos).state
s = GameEngine.chooseDraft(s, optionIndex, replaceSlot = null)   // when s.phase == Phase.DRAFT
s = GameEngine.moveModifier(s, from, to)    // drag-reorder the modifier dock
```

## Android app
```
./gradlew :app:assembleRelease          # APK (needs the Android SDK)
./gradlew :app:recordRoborazziDebug     # app tests + screenshots in app/build/outputs/roborazzi/
```
CI (`.github/workflows/gridlock.yml`) runs all tests, lint, the release build and a security check,
and uploads the APK as the `gridlock-apk` artifact.

**Controls:** press a cell to preview the chain and score, slide to move the preview, lift to place,
slide off the board to cancel. Optional "tap twice to place" in Settings.

**Security / privacy hardening**
- No permissions at all (INTERNET is explicitly stripped); CI fails the build if any appear.
- Only the launcher activity is exported; CI checks this too. No services, receivers or providers.
- No backup and no device-to-device transfer; files live in app-private storage only.
- Save files are treated as untrusted input: strict parser, size limits, never throws (fuzz-tested).
- Atomic writes, so a crash mid-save keeps the previous save.
- R8 shrink/minify in release; security lint checks are fatal.
- Release is currently signed with the debug key for testing. **Create a real upload key before Play.**
