# GRIDLOCK: rule decisions

The GDD left some rules open or contradictory. These are the decisions the engine (`domain/`)
implements. Each one is a single place in code, so changing a decision is cheap.

| # | Open question in the GDD | Decision | Where |
|---|---|---|---|
| 0 | **Chain rule.** The GDD's transitive suit-OR-value links made almost the whole board one chain (the board averaged 3 of 25 cells filled, so space never mattered), and mixed chains are hard to read | **A chain is connected tiles of the same shape, or connected tiles of the same number, whichever is longer.** Shapes and numbers never mix in one chain. Easy to explain in one line and easy to see on screen. | `ChainFinder.kt` |
| 1 | Modifier order: with additive mults, order had no effect | Kept additive (simple, readable). Order matters for **Prism Echo**, which doubles only the base and mult added by modifiers to its **left**. Players reorder to aim the echo. | `Scoring.kt` |
| 2 | Deck (24) is smaller than 60 placements | Draw pile reshuffles from the deck when empty. Spawned (merged) tiles stay on the board and don't join the deck. | `GameEngine.fillHand` |
| 3 | "Leftover moves give bonus gold" but gold is never spent | Dropped. Leftover moves only matter for **Compound**. | (none) |
| 4 | Prism Echo: x2 or x4? | Doubles accumulated base **and** modifier mult at its slot (the chain mult isn't echoed). | `Scoring.kt` |
| 5 | Glass Cannon can push base below 0 | Turn score is clamped to 0. Its penalty applies to any move that doesn't clear. | `Scoring.kt` |
| 6 | Seedling vs. a clear | On a clear the chain is gone, so Seedling does nothing. Otherwise surviving 1s in the chain become 2s after scoring. | `GameEngine.place` |
| 7 | Starter decks share names with M15/M22 | Not implemented yet. **Rename the decks** (e.g. *Golden*, *Wildcard*) when they're built. | (none) |
| 8 | Hand size 3, then 4 | Hand is 3; clearing stage 3 grants +1 (max 4) automatically, on top of the draft pick. | `GameEngine.clearStage` |
| 9 | Ascension tiers 1-3 | Targets interpolate linearly between tier 0 and tier 4, rounded to 5. No other tier effects yet. | `Balance.target` |
| 10 | Draft rarity weights | Common 70 / Rare 25 / Legendary 5. Stage 9's draft doubles legendary. Stage 5's draft guarantees a Rare+. | `GameRules`, `Draft.kt` |
| 11 | Upgrade / Remove / Duplicate tiles | The tiles are pre-picked at random when the draft is offered, so the option card shows exactly which tiles change (no extra picker screen). | `Draft.kt` |
| 12 | Full modifier slots | Taking a modifier needs a slot to replace (any stage). Every draft can be skipped. | `GameEngine.chooseDraft` |
| 13 | Mid-boss lock | During stage 5 the center cell can't take a placement; a tile already there stays. | `GameState.isLocked` |
| 14 | "Post-move" board (Minimalist, Crowded House) | Counted after the clear/spawn. Crosshair and Edge Runner look at the board right after placement, before the clear. | `Scoring.kt` |
| 15 | Clutch Move / First Strike | Clutch: the move that takes moves to 0 (before a Recycler refund). First Strike: the first move of the stage. | `Scoring.kt` |
| 16 | Losing | Out of moves below target, or no free (unlocked) cell left. | `GameEngine.place` |

## Score formula (as implemented)

```
TurnScore = max(0, round( Base x (ChainMult + ModifierMult + PermanentMult) x FinalFactor ))
Chain      = connected same-shape tiles OR connected same-number tiles (longer one)
Base       = sum(chain values) + 25 if clear (chain of 4+) + flat modifier points
ChainMult  = 1.0 + 0.5 x (ChainSize - 1)
FinalFactor = 3 with Singularity on a 6+ chain, else 1
```

Mults are integers in hundredths internally (`250` = 2.5x), so scores are exact and identical on every device.

## Balance (simulated)

Stage targets were calibrated with `sim/` (`--calibrate`): bots play seeded runs and the targets
are nudged until each stage's clear rate matches a gentle curve, then smoothed by hand.

| Stage | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Ascension 0 | 30 | 65 | 115 | 185 | 270 | 370 | 490 | 640 | 840 | 1150 |
| Ascension 4 | 35 | 110 | 195 | 320 | 480 | 740 | 1080 | 1450 | 1900 | 2350 |

Win rate of the bots (1,000-1,500 runs each). A thinking human should do better than the bots.

| Bot | Asc 0 | Asc 1 | Asc 2 | Asc 3 | Asc 4 |
|---|---|---|---|---|---|
| lookahead (plans one move ahead with the known hand) | 38-41% | 28% | 19% | 11% | 7% |
| greedy (best score this turn) | 30-33% | | | | 5% |
| lookahead, never drafts a modifier | 0% (wall at stage 5) | | | | |

- Each stage clears 80-99% of the time and the rate falls smoothly, with no sudden difficulty wall.
- Modifiers are essential: without drafting, stage 5 can't be beaten. The roguelite layer matters.
- **Known gap:** the board rarely gets crowded (about 6 of 25 cells at stage end), so "board full"
  never ends a run. Clutter still costs chain options, but it isn't a threat. Levers if wanted later:
  fewer clears (`clearChainSize` 5), or the board dealing a "junk" tile each stage.
