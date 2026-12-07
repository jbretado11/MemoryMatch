package com.example.memorymatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryGameTest {
    private fun orderedCards() = intArrayOf(0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5)

    @Test
    fun newGameHasSixPairsAndNoProgress() {
        val game = MemoryGame()
        assertEquals(12, game.cards.size)
        for (value in 0..5) assertEquals(2, game.cards.count { it == value })
        assertEquals(0, game.pairsFound)
        assertEquals(0, game.score)
        assertEquals(18, game.movesRemaining)
        assertFalse(game.isFinished)
        assertTrue(game.cards.indices.none { game.isFaceUp(it) })
    }

    @Test
    fun tappingFirstCardTwiceDoesNotUseAMove() {
        val game = MemoryGame(orderedCards())
        assertEquals(MemoryGame.TurnResult.FIRST, game.selectCard(0))
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(0))
        assertTrue(game.isFaceUp(0))
        assertEquals(0, game.moves)
        assertEquals(-1, game.secondIndex)
    }

    @Test
    fun matchingPairStaysVisibleAndCannotBeSelectedAgain() {
        val game = MemoryGame(orderedCards())
        game.selectCard(0)
        assertEquals(MemoryGame.TurnResult.MATCH, game.selectCard(1))
        assertEquals(1, game.moves)
        assertEquals(1, game.pairsFound)
        assertEquals(100, game.score)
        assertTrue(game.isFaceUp(0))
        assertTrue(game.isFaceUp(1))
        assertEquals(-1, game.firstIndex)
        assertEquals(-1, game.secondIndex)
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(0))
        assertEquals(1, game.moves)
    }

    @Test
    fun mismatchBlocksOtherCardsUntilHidden() {
        val game = MemoryGame(orderedCards())
        game.selectCard(0)
        assertEquals(MemoryGame.TurnResult.MISMATCH, game.selectCard(2))
        assertTrue(game.isWaitingForHide)
        assertTrue(game.isFaceUp(0))
        assertTrue(game.isFaceUp(2))
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(1))
        assertFalse(game.useHint())
        assertEquals(1, game.moves)

        game.resolveMismatch()
        assertFalse(game.isWaitingForHide)
        assertFalse(game.isFaceUp(0))
        assertFalse(game.isFaceUp(2))
        assertEquals(MemoryGame.TurnResult.FIRST, game.selectCard(1))
    }

    @Test
    fun resolvingWithoutMismatchDoesNotClearFirstCardOrMatch() {
        val game = MemoryGame(orderedCards())
        game.selectCard(0)
        game.resolveMismatch()
        assertEquals(0, game.firstIndex)
        game.selectCard(1)
        game.resolveMismatch()
        assertTrue(game.isFaceUp(0))
        assertEquals(1, game.pairsFound)
    }

    @Test
    fun winningAwardsUnusedMoveBonusAndStopsPlay() {
        val game = MemoryGame(orderedCards())
        for (index in 0..10 step 2) {
            game.selectCard(index)
            game.selectCard(index + 1)
        }
        assertTrue(game.isWon)
        assertTrue(game.isFinished)
        assertEquals(6, game.moves)
        assertEquals(12, game.movesRemaining)
        assertEquals(720, game.score)
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(0))
        assertFalse(game.useHint())
    }

    @Test
    fun lastAllowedMoveCanStillWin() {
        val game = MemoryGame(
            cards = orderedCards(),
            matched = BooleanArray(12) { it < 10 },
            moves = 17
        )
        game.selectCard(10)
        assertEquals(MemoryGame.TurnResult.MATCH, game.selectCard(11))
        assertTrue(game.isWon)
        assertTrue(game.isFinished)
        assertEquals(0, game.movesRemaining)
        assertEquals(600, game.score)
    }

    @Test
    fun lastMismatchIsVisibleBeforeLossAndNoExtraMoveIsAllowed() {
        val game = MemoryGame(orderedCards(), moves = 17)
        game.selectCard(0)
        game.selectCard(2)
        assertEquals(18, game.moves)
        assertFalse(game.isFinished)
        assertTrue(game.isWaitingForHide)
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(1))

        game.resolveMismatch()
        assertTrue(game.isFinished)
        assertFalse(game.isWon)
        assertEquals(0, game.movesRemaining)
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(0))
        assertFalse(game.useHint())
    }

    @Test
    fun hintIsSingleUseAndDoesNotChangeBoardOrMoves() {
        val game = MemoryGame(orderedCards())
        game.selectCard(0)
        assertTrue(game.useHint())
        assertFalse(game.useHint())
        assertTrue(game.hintUsed)
        assertEquals(0, game.score)
        assertEquals(0, game.moves)
        assertEquals(0, game.firstIndex)
        assertEquals(0, game.pairsFound)
        assertFalse(game.isFaceUp(1))
        game.selectCard(1)
        assertEquals(50, game.score)
    }

    @Test
    fun winningAfterHintSubtractsPenaltyOnce() {
        val game = MemoryGame(orderedCards())
        game.useHint()
        for (index in 0..10 step 2) {
            game.selectCard(index)
            game.selectCard(index + 1)
        }
        assertEquals(670, game.score)
    }

    @Test
    fun constructorRestoresPendingTurnAndAllProgress() {
        val original = MemoryGame(orderedCards())
        original.useHint()
        original.selectCard(0)
        original.selectCard(1)
        original.selectCard(2)
        original.selectCard(4)

        val restored = MemoryGame(
            cards = original.cards.copyOf(),
            matched = original.matched.copyOf(),
            firstIndex = original.firstIndex,
            secondIndex = original.secondIndex,
            moves = original.moves,
            hintUsed = original.hintUsed
        )
        assertTrue(restored.isFaceUp(0))
        assertTrue(restored.isFaceUp(1))
        assertTrue(restored.isFaceUp(2))
        assertTrue(restored.isFaceUp(4))
        assertTrue(restored.isWaitingForHide)
        assertEquals(2, restored.moves)
        assertEquals(1, restored.pairsFound)
        assertEquals(50, restored.score)
        restored.resolveMismatch()
        assertEquals(MemoryGame.TurnResult.FIRST, restored.selectCard(2))
        assertFalse(restored.useHint())
    }

    @Test
    fun constructorRestoresSingleFaceUpCard() {
        val game = MemoryGame(orderedCards(), firstIndex = 8, moves = 4)
        assertTrue(game.isFaceUp(8))
        assertEquals(MemoryGame.TurnResult.MATCH, game.selectCard(9))
        assertEquals(5, game.moves)
    }

    @Test
    fun invalidSelectionsAreIgnored() {
        val game = MemoryGame(orderedCards())
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(-1))
        assertEquals(MemoryGame.TurnResult.IGNORED, game.selectCard(12))
        assertFalse(game.isFaceUp(-1))
        assertEquals(0, game.moves)
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructorRejectsWrongBoardSize() {
        MemoryGame(intArrayOf(0, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructorRejectsUnpairedValues() {
        MemoryGame(IntArray(12) { 0 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructorRejectsWrongMatchedSize() {
        MemoryGame(orderedCards(), BooleanArray(10))
    }
}
