package com.gridlock.sim

import com.gridlock.domain.Balance
import com.gridlock.domain.DraftOption
import com.gridlock.domain.GameEngine
import com.gridlock.domain.GameRules
import com.gridlock.domain.GameState
import com.gridlock.domain.LossReason
import com.gridlock.domain.Phase
import com.gridlock.domain.Pos
import com.gridlock.domain.SeededRng
import java.util.Locale
import kotlin.math.exp

/**
 * Headless balance simulator. Bots play seeded runs and report how far they get, so stage
 * targets are tuned from data instead of guesswork.
 *
 *   report:    gradle :sim:run --args="--runs 2000 --tiers 0,4 --bots greedy,lookahead"
 *   variants:  gradle :sim:run --args="--clear 5 --moves 6"
 *   calibrate: gradle :sim:run --args="--calibrate 0 --bots lookahead --runs 1000 --rounds 10"
 */
fun main(args: Array<String>) {
    val opts = args.toList().chunked(2).associate { it[0].removePrefix("--") to it.getOrElse(1) { "" } }
    val runs = opts["runs"]?.toInt() ?: 2000
    val tiers = opts["tiers"]?.split(",")?.map { it.trim().toInt() } ?: listOf(0, 4)
    val bots = (opts["bots"] ?: "greedy,lookahead").split(",").map { Bot.valueOf(it.trim().uppercase()) }
    val seed = opts["seed"]?.toLong() ?: 1L
    val d = Balance.DEFAULT
    val balance = d.copy(
        baseMoves = opts["moves"]?.toInt() ?: d.baseMoves,
        clearChainSize = opts["clear"]?.toInt() ?: d.clearChainSize,
        clearBonus = opts["bonus"]?.toInt() ?: d.clearBonus,
        chainMultPerTile = opts["perTile"]?.toInt() ?: d.chainMultPerTile,
        targetsTier0 = opts["t0"]?.split(",")?.map { it.trim().toInt() } ?: d.targetsTier0,
        targetsTier4 = opts["t4"]?.split(",")?.map { it.trim().toInt() } ?: d.targetsTier4,
    )
    noDraft = "nodraft" in opts
    println("GRIDLOCK sim | $balance${if (noDraft) " | NO DRAFTS" else ""}\n")

    opts["calibrate"]?.let { tier ->
        calibrate(tier.toInt(), bots.first(), runs, opts["rounds"]?.toInt() ?: 10, seed, balance)
        return
    }
    for (tier in tiers) for (bot in bots) report(tier, bot, simulate(tier, bot, runs, seed, balance), balance)
}

enum class Bot { RANDOM, GREEDY, LOOKAHEAD }

class Stats(val runs: Int) {
    var wins = 0
    val reached = IntArray(GameRules.STAGES + 1)
    val cleared = IntArray(GameRules.STAGES + 1)
    val ratios = Array(GameRules.STAGES + 1) { ArrayList<Double>() }
    /** Occupied cells when each stage ended (cleared or lost). */
    val occupiedAtEnd = LongArray(GameRules.STAGES + 1)
    val losses = mutableMapOf<LossReason, Int>()
    var turns = 0L
    var clears = 0L
    var occupiedSum = 0L

    fun clearRate(stage: Int) = if (reached[stage] == 0) Double.NaN else cleared[stage].toDouble() / reached[stage]
}

fun simulate(tier: Int, bot: Bot, runs: Int, seed: Long, balance: Balance): Stats {
    val st = Stats(runs)
    val seeds = SeededRng(seed + tier * 7919L + bot.ordinal * 104729L)
    repeat(runs) {
        val rng = SeededRng(seeds.nextLong())
        var s = GameEngine.newRun(rng.nextLong(), tier, balance = balance)
        var stage = 0
        while (s.phase == Phase.PLAYING || s.phase == Phase.DRAFT) {
            if (s.stage != stage) { stage = s.stage; st.reached[stage]++ }
            if (s.phase == Phase.DRAFT) { s = draft(s, rng); continue }
            val (h, p) = chooseMove(s, bot, rng)
            val r = GameEngine.place(s, h, p)
            st.turns++
            st.occupiedSum += r.state.board.occupiedCount
            if (r.turn.clears) st.clears++
            if (r.state.phase != Phase.PLAYING) {
                st.ratios[s.stage] += r.state.stageScore.toDouble() / s.target
                st.occupiedAtEnd[s.stage] += r.state.board.occupiedCount
                if (r.state.phase != Phase.LOST) st.cleared[s.stage]++
            }
            s = r.state
        }
        if (s.phase == Phase.WON) st.wins++ else st.losses.merge(s.lossReason!!, 1, Int::plus)
    }
    return st
}

/** Returns (hand index, cell). */
fun chooseMove(s: GameState, bot: Bot, rng: SeededRng): Pair<Int, Pos> {
    val cells = s.placeableCells()
    if (bot == Bot.RANDOM) return rng.nextInt(s.hand.size) to rng.pick(cells)

    val needed = s.target - s.stageScore
    var best: Pair<Int, Pos>? = null
    var bestValue = Double.NEGATIVE_INFINITY
    for (h in s.hand.indices) for (p in cells) {
        val turn = GameEngine.preview(s, h, p) ?: continue
        val occupiedAfter = if (turn.clears) s.board.occupiedCount + 2 - turn.chain.size else s.board.occupiedCount + 1
        var v = turn.score.toDouble()
        if (bot == Bot.LOOKAHEAD) {
            v = if (turn.score >= needed) {
                // Finishes the stage: pick the finisher that leaves the cleanest board.
                1e6 - occupiedAfter * 100.0
            } else {
                val next = GameEngine.place(s, h, p).state
                if (next.phase == Phase.LOST) -1e6 + turn.score
                else turn.score + 0.8 * bestFollowUp(next, s.hand.size - 1) - 0.12 * occupiedAfter * occupiedAfter
            }
        }
        v += rng.nextInt(100) / 1000.0 // random tie-break
        if (v > bestValue) { bestValue = v; best = h to p }
    }
    return best!!
}

/** Best next-turn score using only tiles that were already in hand (no peeking at new draws). */
private fun bestFollowUp(s: GameState, knownTiles: Int): Double {
    var best = 0
    for (h in 0 until knownTiles) for (p in s.placeableCells()) {
        val sc = GameEngine.preview(s, h, p)?.score ?: continue
        if (sc > best) best = sc
    }
    return best.toDouble()
}

/** --nodraft: the bot skips every draft (measures how much modifiers matter). */
var noDraft = false

/** Prefer the rarest modifier; when full, swap out a commoner one; otherwise skip. */
fun draft(s: GameState, rng: SeededRng): GameState {
    if (noDraft) return GameEngine.skipDraft(s)
    val mods = s.draftOptions.withIndex().filter { it.value is DraftOption.AddModifier }
    val bestIdx = mods.maxByOrNull { (it.value as DraftOption.AddModifier).modifier.rarity.ordinal * 10 + rng.nextInt(10) }
        ?: return GameEngine.skipDraft(s)
    val pick = (bestIdx.value as DraftOption.AddModifier).modifier
    if (s.modifiers.size < GameRules.MAX_MODIFIERS) return GameEngine.chooseDraft(s, bestIdx.index)
    val weakest = s.modifiers.withIndex().minBy { it.value.rarity.ordinal }
    return if (weakest.value.rarity < pick.rarity) GameEngine.chooseDraft(s, bestIdx.index, weakest.index)
    else GameEngine.skipDraft(s)
}

/**
 * Desired clear rate per stage (given the stage was reached) for the calibration bot.
 * Tier 0: gentle, the bot wins ~40%. Tier 4: the bot wins ~5%.
 */
val DESIRED = mapOf(
    0 to doubleArrayOf(0.99, 0.98, 0.97, 0.95, 0.92, 0.92, 0.90, 0.88, 0.85, 0.80),
    4 to doubleArrayOf(0.97, 0.92, 0.85, 0.80, 0.74, 0.74, 0.72, 0.70, 0.68, 0.66),
)

/** Nudges stage targets until the bot's per-stage clear rates match [DESIRED]. */
fun calibrate(tier: Int, bot: Bot, runs: Int, rounds: Int, seed: Long, start: Balance) {
    require(tier == 0 || tier == 4) { "calibrate tier 0 or 4" }
    val desired = DESIRED.getValue(tier)
    val targets = (if (tier == 0) start.targetsTier0 else start.targetsTier4).map { it.toDouble() }.toMutableList()
    for (round in 1..rounds) {
        val bal = if (tier == 0) start.copy(targetsTier0 = targets.map(::nice)) else start.copy(targetsTier4 = targets.map(::nice))
        val st = simulate(tier, bot, runs, seed + round, bal)
        println("round $round: win ${pct(st.wins, st.runs)} | targets ${targets.map(::nice)}")
        println("  clear|reached " + (1..10).joinToString(" ") { String.format(Locale.US, "%.2f", st.clearRate(it)) })
        for (i in 0 until GameRules.STAGES) {
            val r = st.clearRate(i + 1)
            if (st.reached[i + 1] < 30 || r.isNaN()) continue
            targets[i] *= exp(1.5 * (r - desired[i])).coerceIn(0.75, 1.3)
        }
        for (i in 1 until targets.size) targets[i] = maxOf(targets[i], targets[i - 1] * 1.15)
    }
    println("\nCalibrated tier $tier targets: ${targets.map(::nice)}")
}

/** Round to a friendly number: 5s under 200, 10s under 1000, 50s above. */
fun nice(x: Double): Int = when {
    x < 200 -> (Math.round(x / 5) * 5).toInt()
    x < 1000 -> (Math.round(x / 10) * 10).toInt()
    else -> (Math.round(x / 50) * 50).toInt()
}

fun pct(a: Int, b: Int) = if (b == 0) "   -  " else String.format(Locale.US, "%5.1f%%", 100.0 * a / b)

fun report(tier: Int, bot: Bot, st: Stats, balance: Balance) {
    fun median(l: List<Double>) = if (l.isEmpty()) "  -  " else String.format(Locale.US, "%5.2f", l.sorted()[l.size / 2])
    println("== Ascension $tier | ${bot.name.lowercase()} bot ==")
    println(
        "win ${pct(st.wins, st.runs)} | clears/turn ${String.format(Locale.US, "%.2f", st.clears.toDouble() / maxOf(1, st.turns))}" +
            " | avg occupied ${String.format(Locale.US, "%.1f", st.occupiedSum.toDouble() / maxOf(1, st.turns))}" +
            " | losses: " + st.losses.entries.joinToString { "${it.key.name.lowercase()} ${pct(it.value, st.runs)}" },
    )
    println("stage  target  reached  cleared|reached  median score/target  board cells at end")
    for (stage in 1..GameRules.STAGES) {
        println(
            String.format(Locale.US, "%5d  %6d  ", stage, balance.target(stage, tier)) +
                "${pct(st.reached[stage], st.runs)}       ${pct(st.cleared[stage], st.reached[stage])}           " +
                median(st.ratios[stage]) + "               " +
                (if (st.reached[stage] == 0) "-" else String.format(Locale.US, "%4.1f", st.occupiedAtEnd[stage].toDouble() / st.reached[stage])),
        )
    }
    println()
}
