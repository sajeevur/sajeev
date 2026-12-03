package com.gridlock.sim

import com.gridlock.domain.DraftOption
import com.gridlock.domain.GameEngine
import com.gridlock.domain.GameRules
import com.gridlock.domain.GameState
import com.gridlock.domain.LossReason
import com.gridlock.domain.Phase
import com.gridlock.domain.Pos
import com.gridlock.domain.SeededRng
import java.util.Locale

/**
 * Headless balance simulator. Bots play thousands of seeded runs per Ascension tier and report
 * how far they get, so stage targets can be tuned from data instead of guesswork.
 *
 *   gradle :sim:run --args="--runs 2000 --tiers 0,4 --bots random,greedy,planner"
 */
fun main(args: Array<String>) {
    val opts = args.toList().chunked(2).associate { it[0].removePrefix("--") to it.getOrElse(1) { "" } }
    val runs = opts["runs"]?.toInt() ?: 2000
    val tiers = opts["tiers"]?.split(",")?.map { it.trim().toInt() } ?: listOf(0, 4)
    val bots = (opts["bots"] ?: "random,greedy,planner").split(",").map { Bot.valueOf(it.trim().uppercase()) }
    val seed = opts["seed"]?.toLong() ?: 1L

    println("GRIDLOCK balance sim: $runs runs per bot per tier (seed $seed)\n")
    for (tier in tiers) for (bot in bots) report(tier, bot, simulate(tier, bot, runs, seed))
}

enum class Bot { RANDOM, GREEDY, PLANNER }

class Stats(val runs: Int) {
    var wins = 0
    val reached = IntArray(GameRules.STAGES + 1)
    val cleared = IntArray(GameRules.STAGES + 1)
    /** Final score / target for each attempt of each stage. */
    val ratios = Array(GameRules.STAGES + 1) { ArrayList<Double>() }
    val losses = mutableMapOf<LossReason, Int>()
    var turns = 0L
    var turnScore = 0L
    var clears = 0L
}

fun simulate(tier: Int, bot: Bot, runs: Int, seed: Long): Stats {
    val st = Stats(runs)
    val seeds = SeededRng(seed + tier * 7919L + bot.ordinal * 104729L)
    repeat(runs) {
        val rng = SeededRng(seeds.nextLong())
        var s = GameEngine.newRun(rng.nextLong(), tier)
        var stage = 0
        while (s.phase != Phase.WON && s.phase != Phase.LOST) {
            if (s.stage != stage) { stage = s.stage; st.reached[stage]++ }
            when (s.phase) {
                Phase.PLAYING -> {
                    val (h, p) = chooseMove(s, bot, rng)
                    val r = GameEngine.place(s, h, p)
                    st.turns++; st.turnScore += r.turn.score
                    if (r.turn.clears) st.clears++
                    if (r.state.phase != Phase.PLAYING) {
                        st.ratios[s.stage] += r.state.stageScore.toDouble() / s.target
                        if (r.state.phase != Phase.LOST) st.cleared[s.stage]++
                    }
                    s = r.state
                }
                Phase.DRAFT -> s = draft(s, rng)
                else -> Unit
            }
        }
        if (s.phase == Phase.WON) st.wins++ else st.losses.merge(s.lossReason!!, 1, Int::plus)
    }
    return st
}

/** Returns (hand index, cell). */
fun chooseMove(s: GameState, bot: Bot, rng: SeededRng): Pair<Int, Pos> {
    val cells = s.placeableCells()
    if (bot == Bot.RANDOM) return rng.nextInt(s.hand.size) to rng.pick(cells)

    var best: Pair<Int, Pos>? = null
    var bestValue = Double.NEGATIVE_INFINITY
    for (h in s.hand.indices) for (p in cells) {
        val turn = GameEngine.preview(s, h, p) ?: continue
        val occupiedAfter = if (turn.clears) s.board.occupiedCount + 2 - turn.chain.size else s.board.occupiedCount + 1
        var v = turn.score.toDouble()
        if (bot == Bot.PLANNER) {
            // Keep the board open (it never wipes) unless this move wins the stage.
            val needed = s.target - s.stageScore
            if (turn.score < needed) v -= 4.0 * occupiedAfter * occupiedAfter / 25.0
        }
        v += rng.nextInt(100) / 1000.0 // random tie-break
        if (v > bestValue) { bestValue = v; best = h to p }
    }
    return best!!
}

/** Prefer the rarest modifier; when full, swap out a commoner one; otherwise skip. */
fun draft(s: GameState, rng: SeededRng): GameState {
    val mods = s.draftOptions.withIndex().filter { it.value is DraftOption.AddModifier }
    val bestIdx = mods.maxByOrNull { (it.value as DraftOption.AddModifier).modifier.rarity.ordinal * 10 + rng.nextInt(10) }
        ?: return GameEngine.skipDraft(s)
    val pick = (bestIdx.value as DraftOption.AddModifier).modifier
    if (s.modifiers.size < GameRules.MAX_MODIFIERS) return GameEngine.chooseDraft(s, bestIdx.index)
    val weakest = s.modifiers.withIndex().minBy { it.value.rarity.ordinal }
    return if (weakest.value.rarity < pick.rarity) GameEngine.chooseDraft(s, bestIdx.index, weakest.index)
    else GameEngine.skipDraft(s)
}

fun report(tier: Int, bot: Bot, st: Stats) {
    fun pct(a: Int, b: Int) = if (b == 0) "   -  " else String.format(Locale.US, "%5.1f%%", 100.0 * a / b)
    fun median(l: List<Double>) = if (l.isEmpty()) "  -  " else String.format(Locale.US, "%5.2f", l.sorted()[l.size / 2])
    println("== Ascension $tier | ${bot.name.lowercase()} bot ==")
    println(
        "win ${pct(st.wins, st.runs)} | avg turn score ${st.turnScore / maxOf(1, st.turns)}" +
            " | clears/turn ${String.format(Locale.US, "%.2f", st.clears.toDouble() / maxOf(1, st.turns))}" +
            " | losses: " + st.losses.entries.joinToString { "${it.key.name.lowercase()} ${pct(it.value, st.runs)}" },
    )
    println("stage  target  reached  cleared|reached  median score/target")
    for (stage in 1..GameRules.STAGES) {
        println(
            String.format(Locale.US, "%5d  %6d  ", stage, GameRules.target(stage, tier)) +
                "${pct(st.reached[stage], st.runs)}       ${pct(st.cleared[stage], st.reached[stage])}           " +
                median(st.ratios[stage]),
        )
    }
    println()
}
