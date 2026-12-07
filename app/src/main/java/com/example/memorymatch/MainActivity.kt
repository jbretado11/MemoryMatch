package com.example.memorymatch

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {
    private var game = MemoryGame()
    private var started = false
    private var playerName = ""
    private var showingHint = false
    private lateinit var board: GridLayout
    private lateinit var cardNames: Array<String>
    private val cardButtons = mutableListOf<MaterialButton>()

    private val resultsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) startRound()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applyInsets()
        setSupportActionBar(findViewById(R.id.toolbar))
        ViewCompat.setAccessibilityHeading(findViewById(R.id.setup_title), true)
        ViewCompat.setAccessibilityHeading(findViewById(R.id.player_label), true)
        board = findViewById(R.id.board)
        cardNames = resources.getStringArray(R.array.card_names)

        if (savedInstanceState != null) {
            started = savedInstanceState.getBoolean("started")
            playerName = savedInstanceState.getString("playerName", "")
            showingHint = savedInstanceState.getBoolean("showingHint")
            savedInstanceState.getIntArray("cards")?.let { cards ->
                game = MemoryGame(
                    cards,
                    savedInstanceState.getBooleanArray("matched") ?: BooleanArray(12),
                    savedInstanceState.getInt("firstIndex", -1),
                    savedInstanceState.getInt("secondIndex", -1),
                    savedInstanceState.getInt("moves"),
                    savedInstanceState.getBoolean("hintUsed")
                )
            }
        }

        createBoard()
        findViewById<View>(R.id.start_button).setOnClickListener {
            val nameField = findViewById<EditText>(R.id.player_name)
            playerName = nameField.text.toString().trim().ifBlank { getString(R.string.default_player) }
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(nameField.windowToken, 0)
            nameField.clearFocus()
            startRound()
        }
        findViewById<View>(R.id.hide_hint_button).setOnClickListener {
            showingHint = false
            game.resolveMismatch()
            renderBoard()
        }
        findViewById<View>(R.id.view_results).setOnClickListener {
            resultsLauncher.launch(ResultActivity.newIntent(this, playerName, game))
        }
        renderBoard()
    }

    private fun applyInsets() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val padding = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(padding.left, padding.top, padding.right, padding.bottom)
            insets
        }
    }

    private fun createBoard() {
        val fontScale = resources.configuration.fontScale
        val comfortableColumns = ((resources.configuration.screenWidthDp - 40) / (64 * fontScale)).toInt()
        val columns = minOf(resources.getInteger(R.integer.board_columns), comfortableColumns).coerceAtLeast(2)
        board.columnCount = columns
        game.cards.indices.forEach { index ->
            val button = MaterialButton(this).apply {
                layoutParams = GridLayout.LayoutParams(
                    GridLayout.spec(index / columns), GridLayout.spec(index % columns, 1f)
                ).apply {
                    width = 0
                    height = dp(maxOf(88, (60 * fontScale).toInt()))
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setPadding(dp(2), dp(4), dp(2), dp(4))
                minWidth = 0
                minimumWidth = 0
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(14)
                textSize = 14f
                isAllCaps = false
                setTextColor(ContextCompat.getColor(context, R.color.navy))
                setOnClickListener { selectCard(index) }
            }
            cardButtons.add(button)
            board.addView(button)
        }
    }

    private fun startRound() {
        game = MemoryGame()
        started = true
        showingHint = false
        renderBoard()
    }

    private fun selectCard(index: Int) {
        if (showingHint) return
        val previous = game.firstIndex
        val result = game.selectCard(index)
        if (result == MemoryGame.TurnResult.IGNORED) return
        renderBoard()
        animateCard(cardButtons[index])
        if (result == MemoryGame.TurnResult.MATCH) {
            if (previous >= 0) animateCard(cardButtons[previous])
            if (!game.isFinished) {
                findViewById<TextView>(R.id.status_text).text =
                    getString(R.string.match_announcement, game.pairsFound, game.score)
            }
        }
    }

    private fun renderBoard() {
        findViewById<View>(R.id.setup_panel).visibility = if (started) View.GONE else View.VISIBLE
        findViewById<View>(R.id.game_panel).visibility = if (started) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.player_label).text = getString(R.string.player_greeting, playerName)
        findViewById<TextView>(R.id.score_text).text = getString(R.string.score_label, game.score)
        findViewById<TextView>(R.id.moves_text).text = getString(R.string.moves_label, game.movesRemaining)
        findViewById<TextView>(R.id.pairs_text).text = getString(R.string.pairs_label, game.pairsFound)
        val status = when {
            showingHint -> R.string.status_hint
            game.isWon -> R.string.status_won
            game.isFinished -> R.string.status_lost
            game.isWaitingForHide -> R.string.status_mismatch
            game.firstIndex >= 0 -> R.string.status_first
            game.moves > 0 -> R.string.status_try_again
            else -> R.string.status_ready
        }
        findViewById<TextView>(R.id.status_text).setText(status)
        findViewById<MaterialButton>(R.id.hide_hint_button).apply {
            visibility = if (showingHint || game.isWaitingForHide) View.VISIBLE else View.GONE
            setText(R.string.hide_cards)
        }
        findViewById<View>(R.id.view_results).visibility = if (game.isFinished) View.VISIBLE else View.GONE

        cardButtons.forEachIndexed { index, button ->
            val name = cardNames[game.cards[index]]
            val faceUp = game.isFaceUp(index) || showingHint
            button.text = if (faceUp) name else getString(R.string.card_back)
            val description = when {
                game.matched[index] -> getString(R.string.card_matched_description, index + 1, name)
                showingHint -> getString(R.string.hint_card_description, index + 1, name)
                faceUp -> getString(R.string.card_face_description, index + 1, name)
                else -> getString(R.string.card_hidden_description, index + 1)
            }
            button.contentDescription = description
            // Disabled cards remain readable by accessibility services.
            button.isEnabled = !game.isFinished && !showingHint && !game.isWaitingForHide &&
                !game.matched[index] && index != game.firstIndex
            val color = when {
                game.matched[index] -> R.color.card_match
                faceUp -> R.color.card_face
                else -> R.color.card_back
            }
            button.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))
        }
        invalidateOptionsMenu()
    }

    private fun animateCard(card: View) {
        val shrink = AnimatorSet().apply {
            playTogether(ObjectAnimator.ofFloat(card, "scaleX", 1f, 0.92f),
                ObjectAnimator.ofFloat(card, "scaleY", 1f, 0.92f))
            duration = 90
        }
        val expand = AnimatorSet().apply {
            playTogether(ObjectAnimator.ofFloat(card, "scaleX", 0.92f, 1f),
                ObjectAnimator.ofFloat(card, "scaleY", 0.92f, 1f))
            duration = 130
        }
        AnimatorSet().apply { playSequentially(shrink, expand); start() }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.game_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_hint).apply {
            isVisible = started
            isEnabled = !game.hintUsed && !game.isFinished && !game.isWaitingForHide
        }
        menu.findItem(R.id.action_restart).isVisible = started
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_hint -> {
                if (game.useHint()) { showingHint = true; renderBoard() }
                true
            }
            R.id.action_restart -> {
                if (game.isFinished) startRound() else {
                    MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.restart_title).setMessage(R.string.restart_message)
                        .setPositiveButton(R.string.restart) { _, _ -> startRound() }
                        .setNegativeButton(R.string.cancel, null).show()
                }
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("started", started)
        outState.putString("playerName", playerName)
        outState.putBoolean("showingHint", showingHint)
        outState.putIntArray("cards", game.cards)
        outState.putBooleanArray("matched", game.matched)
        outState.putInt("firstIndex", game.firstIndex)
        outState.putInt("secondIndex", game.secondIndex)
        outState.putInt("moves", game.moves)
        outState.putBoolean("hintUsed", game.hintUsed)
        super.onSaveInstanceState(outState)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
