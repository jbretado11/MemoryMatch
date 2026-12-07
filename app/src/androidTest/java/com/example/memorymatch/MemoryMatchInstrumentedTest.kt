package com.example.memorymatch

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.appbar.MaterialToolbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MemoryMatchInstrumentedTest {

    @Test
    fun startingGameUsesPlayerNameAndShowsTwelveCards() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.player_name).setText("Jordan")
                activity.findViewById<View>(R.id.start_button).performClick()

                assertFalse(activity.findViewById<View>(R.id.setup_panel).isShown)
                assertTrue(activity.findViewById<View>(R.id.game_panel).isShown)
                assertTrue(
                    activity.findViewById<TextView>(R.id.player_label)
                        .text.toString().contains("Jordan")
                )
                assertEquals(12, activity.findViewById<ViewGroup>(R.id.board).childCount)
            }
        }
    }

    @Test
    fun revealedCardAndProgressSurviveActivityRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var cardText = ""
            var cardDescription = ""
            var scoreText = ""
            var movesText = ""

            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.player_name).setText("Sam")
                activity.findViewById<View>(R.id.start_button).performClick()
                val firstCard = activity.findViewById<ViewGroup>(R.id.board)
                    .getChildAt(0) as TextView
                val hiddenText = firstCard.text.toString()
                firstCard.performClick()

                cardText = firstCard.text.toString()
                cardDescription = firstCard.contentDescription.toString()
                scoreText = activity.findViewById<TextView>(R.id.score_text).text.toString()
                movesText = activity.findViewById<TextView>(R.id.moves_text).text.toString()
                assertNotEquals(hiddenText, cardText)
            }

            // Android recreates the activity on rotation or when reclaiming its resources.
            scenario.recreate()

            scenario.onActivity { activity ->
                val firstCard = activity.findViewById<ViewGroup>(R.id.board)
                    .getChildAt(0) as TextView
                assertTrue(activity.findViewById<View>(R.id.game_panel).isShown)
                assertEquals(cardText, firstCard.text.toString())
                assertEquals(cardDescription, firstCard.contentDescription.toString())
                assertEquals(scoreText, activity.findViewById<TextView>(R.id.score_text).text.toString())
                assertEquals(movesText, activity.findViewById<TextView>(R.id.moves_text).text.toString())
                assertTrue(
                    activity.findViewById<TextView>(R.id.player_label)
                        .text.toString().contains("Sam")
                )
            }
        }
    }

    @Test
    fun nameEntrySurvivesRecreationBeforeStarting() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.player_name).setText("Taylor")
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.setup_panel).isShown)
                assertEquals(
                    "Taylor",
                    activity.findViewById<EditText>(R.id.player_name).text.toString()
                )
            }
        }
    }

    @Test
    fun winningRoundShowsResultsAndPlayAgainStartsFreshRound() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var expectedScore = ""
            scenario.onActivity { activity ->
                startGame(activity, "Riley")
                showHint(activity)
                val board = activity.findViewById<ViewGroup>(R.id.board)
                val pairs = (0 until board.childCount).groupBy {
                    (board.getChildAt(it) as TextView).text.toString()
                }.values
                assertEquals(6, pairs.size)
                activity.findViewById<View>(R.id.hide_hint_button).performClick()

                // Use only the card names disclosed by the game's visible hint.
                pairs.forEach { pair ->
                    assertEquals(2, pair.size)
                    board.getChildAt(pair[0]).performClick()
                    board.getChildAt(pair[1]).performClick()
                }
                assertTrue(activity.findViewById<View>(R.id.view_results).isShown)
                expectedScore = activity.getString(R.string.final_score, 670)
                activity.findViewById<View>(R.id.view_results).performClick()
            }

            onView(withId(R.id.result_title)).check(matches(withText(R.string.result_win)))
            onView(withId(R.id.result_score)).check(matches(withText(expectedScore)))
            onView(withId(R.id.share_button)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.play_again_button)).perform(scrollTo(), click())

            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.game_panel).isShown)
                assertEquals(activity.getString(R.string.score_label, 0),
                    activity.findViewById<TextView>(R.id.score_text).text.toString())
                assertEquals(activity.getString(R.string.moves_label, 18),
                    activity.findViewById<TextView>(R.id.moves_text).text.toString())
                assertFalse(activity.findViewById<View>(R.id.view_results).isShown)
                assertTrue(activity.findViewById<TextView>(R.id.player_label)
                    .text.toString().contains("Riley"))
                val board = activity.findViewById<ViewGroup>(R.id.board)
                repeat(board.childCount) { index ->
                    assertEquals(activity.getString(R.string.card_back),
                        (board.getChildAt(index) as TextView).text.toString())
                    assertTrue(board.getChildAt(index).isEnabled)
                }
            }
        }
    }

    @Test
    fun hintAndPendingMismatchSurviveRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var preview = emptyList<String>()
            var otherCard = -1
            scenario.onActivity { activity ->
                startGame(activity, "Avery")
                showHint(activity)
                preview = boardTexts(activity)
                otherCard = preview.indexOfFirst { it != preview[0] }
                assertTrue(otherCard > 0)
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                assertEquals(preview, boardTexts(activity))
                assertTrue(activity.findViewById<View>(R.id.hide_hint_button).isShown)
                activity.findViewById<View>(R.id.hide_hint_button).performClick()
                val board = activity.findViewById<ViewGroup>(R.id.board)
                board.getChildAt(0).performClick()
                board.getChildAt(otherCard).performClick()
                assertEquals(activity.getString(R.string.moves_label, 17),
                    activity.findViewById<TextView>(R.id.moves_text).text.toString())
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                val board = activity.findViewById<ViewGroup>(R.id.board)
                assertEquals(preview[0], (board.getChildAt(0) as TextView).text.toString())
                assertEquals(preview[otherCard],
                    (board.getChildAt(otherCard) as TextView).text.toString())
                assertTrue(activity.findViewById<View>(R.id.hide_hint_button).isShown)
                repeat(board.childCount) { assertFalse(board.getChildAt(it).isEnabled) }
                activity.findViewById<View>(R.id.hide_hint_button).performClick()
                assertTrue(boardTexts(activity).all { it == activity.getString(R.string.card_back) })
                assertEquals(activity.getString(R.string.moves_label, 17),
                    activity.findViewById<TextView>(R.id.moves_text).text.toString())

                // The used hint must remain unavailable after both recreations.
                showHint(activity)
                assertFalse(activity.findViewById<View>(R.id.hide_hint_button).isShown)
            }
        }
    }

    @Test
    fun landscapeRotationReflowsBoardAndKeepsRevealedCard() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var revealedCard = ""
            scenario.onActivity { activity ->
                startGame(activity, "Casey")
                val board = activity.findViewById<ViewGroup>(R.id.board)
                board.getChildAt(0).performClick()
                revealedCard = (board.getChildAt(0) as TextView).text.toString()
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }

            var landscape = false
            val deadline = SystemClock.uptimeMillis() + 5000
            while (!landscape && SystemClock.uptimeMillis() < deadline) {
                scenario.onActivity {
                    landscape = it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
                if (!landscape) SystemClock.sleep(100)
            }
            assertTrue("Activity should rotate to landscape", landscape)

            scenario.onActivity { activity ->
                val board = activity.findViewById<GridLayout>(R.id.board)
                assertEquals(6, board.columnCount)
                assertEquals(12, board.childCount)
                assertEquals(revealedCard, (board.getChildAt(0) as TextView).text.toString())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    private fun startGame(activity: MainActivity, name: String) {
        activity.findViewById<EditText>(R.id.player_name).setText(name)
        activity.findViewById<View>(R.id.start_button).performClick()
    }

    private fun showHint(activity: MainActivity) {
        val toolbar = activity.findViewById<MaterialToolbar>(R.id.toolbar)
        val hint = toolbar.menu.findItem(R.id.action_hint)
        activity.onOptionsItemSelected(hint)
    }

    private fun boardTexts(activity: MainActivity): List<String> {
        val board = activity.findViewById<ViewGroup>(R.id.board)
        return (0 until board.childCount).map { (board.getChildAt(it) as TextView).text.toString() }
    }
}
