package com.example.memorymatch

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class ResultActivity : AppCompatActivity() {
    companion object {
        fun newIntent(context: Context, name: String, game: MemoryGame): Intent {
            return Intent(context, ResultActivity::class.java).apply {
                putExtra("player", name)
                putExtra("score", game.score)
                putExtra("pairs", game.pairsFound)
                putExtra("moves", game.moves)
                putExtra("won", game.isWon)
                putExtra("hint", game.hintUsed)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val padding = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(padding.left, padding.top, padding.right, padding.bottom)
            insets
        }
        setSupportActionBar(findViewById(R.id.toolbar))
        ViewCompat.setAccessibilityHeading(findViewById(R.id.result_title), true)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        val player = intent.getStringExtra("player") ?: getString(R.string.default_player)
        val score = intent.getIntExtra("score", 0)
        val pairs = intent.getIntExtra("pairs", 0)
        val moves = intent.getIntExtra("moves", 0)
        val won = intent.getBooleanExtra("won", false)

        findViewById<TextView>(R.id.result_title).setText(
            if (won) R.string.result_win else R.string.result_lose)
        findViewById<TextView>(R.id.result_message).text = getString(
            if (won) R.string.result_win_message else R.string.result_lose_message, player)
        findViewById<TextView>(R.id.result_score).text = getString(R.string.final_score, score)
        findViewById<TextView>(R.id.result_detail).text = getString(R.string.result_detail, pairs, moves)
        findViewById<TextView>(R.id.result_hint).setText(
            if (intent.getBooleanExtra("hint", false)) R.string.result_hint_used else R.string.result_no_hint)

        findViewById<View>(R.id.play_again_button).setOnClickListener {
            setResult(RESULT_OK)
            finish()
        }
        findViewById<View>(R.id.share_button).setOnClickListener {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, getString(R.string.share_message, player, score, pairs, moves))
            }
            try {
                startActivity(Intent.createChooser(share, getString(R.string.share_score)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.no_share_app, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
