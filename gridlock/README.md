# GRIDLOCK

Minimalist score-combo puzzle roguelite for Android (Kotlin). Separate project from the
Firewall app in the repo root; it has its own Gradle build.

## Modules
- `domain/`: the whole game rules engine in pure Kotlin (no Android imports): board, BFS chains,
  scoring, the 24 modifiers, stages, drafts, seeded RNG. Immutable `GameState`; every move returns a new one.
- `sim/`: headless balance simulator. Bots play thousands of seeded runs and print per-stage clear rates.
- `app/` (later): Jetpack Compose UI on top of `domain`.

Rule decisions that the GDD left open are listed in [RULES.md](RULES.md).

## Commands
```
./gradlew :domain:test                       # unit tests
./gradlew :sim:run --args="--runs 2000"      # balance report, tiers 0 and 4
./gradlew :sim:run --args="--runs 5000 --tiers 0,1,2,3,4 --bots greedy --seed 7"
```
Bots: `random` (baseline), `greedy` (highest score this turn), `planner` (greedy plus keeping the board open).

## Engine API (for the UI)
```kotlin
var s = GameEngine.newRun(seed, ascension = 0)
GameEngine.preview(s, handIndex, pos)       // TurnBreakdown for the touch-down highlight, or null if illegal
s = GameEngine.place(s, handIndex, pos).state
s = GameEngine.chooseDraft(s, optionIndex, replaceSlot = null)   // when s.phase == Phase.DRAFT
s = GameEngine.moveModifier(s, from, to)    // drag-reorder the modifier dock
```
