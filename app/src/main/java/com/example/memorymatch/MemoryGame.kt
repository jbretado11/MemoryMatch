package com.example.memorymatch

class MemoryGame(
    val cards: IntArray = (0..5).flatMap { listOf(it, it) }.shuffled().toIntArray(),
    val matched: BooleanArray = BooleanArray(12),
    var firstIndex: Int = -1,
    var secondIndex: Int = -1,
    var moves: Int = 0,
    var hintUsed: Boolean = false
) {
    enum class TurnResult {
        IGNORED, FIRST, MATCH, MISMATCH
    }

    companion object {
        const val MAX_MOVES = 18
    }

    init {
        require(cards.size == 12) { "The board needs twelve cards." }
        require((0..5).all { value -> cards.count { it == value } == 2 }) {
            "The board needs two cards of each value from zero through five."
        }
        require(matched.size == cards.size) { "Every card needs a matched state." }
        require(firstIndex in -1..11 && secondIndex in -1..11) {
            "Selected card positions must be on the board."
        }
        require(secondIndex == -1 || (firstIndex >= 0 && firstIndex != secondIndex)) {
            "A second selected card needs a different first card."
        }
        require(moves >= 0) { "Moves cannot be negative." }
    }

    val pairsFound: Int
        get() = matched.count { it } / 2

    val isWon: Boolean
        get() = pairsFound == 6

    val movesRemaining: Int
        get() = (MAX_MOVES - moves).coerceAtLeast(0)

    val isWaitingForHide: Boolean
        get() = secondIndex >= 0 && !matched[firstIndex] && !matched[secondIndex]

    // Let the player see their final mismatched pair before ending the game.
    val isFinished: Boolean
        get() = isWon || (moves >= MAX_MOVES && !isWaitingForHide)

    val score: Int
        get() {
            val pairPoints = pairsFound * 100
            val hintPenalty = if (hintUsed) 50 else 0
            val winBonus = if (isWon) movesRemaining * 10 else 0
            return (pairPoints - hintPenalty + winBonus).coerceAtLeast(0)
        }

    fun isFaceUp(index: Int): Boolean {
        if (index !in cards.indices) return false
        return matched[index] || index == firstIndex || index == secondIndex
    }

    fun selectCard(index: Int): TurnResult {
        if (index !in cards.indices || isWon || moves >= MAX_MOVES || isWaitingForHide) {
            return TurnResult.IGNORED
        }
        if (matched[index] || index == firstIndex) return TurnResult.IGNORED

        if (firstIndex == -1) {
            firstIndex = index
            return TurnResult.FIRST
        }

        secondIndex = index
        moves++
        if (cards[firstIndex] == cards[secondIndex]) {
            matched[firstIndex] = true
            matched[secondIndex] = true
            firstIndex = -1
            secondIndex = -1
            return TurnResult.MATCH
        }
        return TurnResult.MISMATCH
    }

    fun resolveMismatch() {
        if (!isWaitingForHide) return
        firstIndex = -1
        secondIndex = -1
    }

    fun useHint(): Boolean {
        if (hintUsed || isFinished || isWaitingForHide) return false
        hintUsed = true
        return true
    }
}
