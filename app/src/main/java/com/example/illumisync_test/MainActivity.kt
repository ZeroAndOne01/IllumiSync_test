package com.example.illumisync_test

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var connectionStatus: TextView
    private lateinit var connectButton: Button
    private lateinit var connectionProgress: ProgressBar

    companion object {
        const val EXTRA_IS_ADMIN = "isAdmin"
        const val EXTRA_USERNAME = "username"

        private const val ADMIN_USERNAME = "admin"
        private const val ADMIN_PASSWORD = "Admin@123"

        // Remembers connection until the app process is terminated.
        var hasConnectedThisSession = false
            private set

        fun logout(context: Context) {
            SessionAuth.logout()

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            }

            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createDefaultAdmin()

        if (hasConnectedThisSession) {
            showMainScreen()
        } else {
            showConnectionScreen()
        }
    }

    // ---------------------------------------------------------
    // DEFAULT ADMIN ACCOUNT
    // ---------------------------------------------------------

    private fun createDefaultAdmin() {
        val prefs = getSharedPreferences(
            "IllumiSyncAccounts",
            Context.MODE_PRIVATE
        )

        val adminKey = "account_$ADMIN_USERNAME"

        if (!prefs.contains(adminKey)) {
            prefs.edit()
                .putString(adminKey, hashPassword(ADMIN_PASSWORD))
                .apply()
        }
    }

    private fun hashPassword(password: String): String {
        val bytes = java.security.MessageDigest
            .getInstance("SHA-256")
            .digest(password.toByteArray())

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

    // ---------------------------------------------------------
    // CONNECTION SCREEN
    // ---------------------------------------------------------

    private fun showConnectionScreen() {
        setContentView(R.layout.activity_connection)

        connectionStatus = findViewById(R.id.connectionStatus)
        connectButton = findViewById(R.id.connectButton)
        connectionProgress = findViewById(R.id.connectionProgress)

        connectButton.setOnClickListener {
            simulateConnection()
        }
    }

    private fun simulateConnection() {
        connectButton.isEnabled = false
        connectionProgress.visibility = View.VISIBLE

        connectionStatus.text = "Connecting to IllumiSync..."

        connectButton.postDelayed({

            if (isFinishing || isDestroyed) return@postDelayed

            connectionProgress.visibility = View.GONE
            connectionStatus.text = "Connected successfully!"

            // Save connection state for this running app session.
            hasConnectedThisSession = true

            Toast.makeText(
                this,
                "Successfully connected to IllumiSync!",
                Toast.LENGTH_SHORT
            ).show()

            showMainScreen()

        }, 1000)
    }

    // ---------------------------------------------------------
    // MAIN HOME SCREEN
    // ---------------------------------------------------------

    private fun showMainScreen() {
        setContentView(R.layout.activity_main)

        val dateText = findViewById<TextView>(R.id.dateText)

        dateText.text = SimpleDateFormat(
            "EEEE, MMMM d, yyyy",
            Locale.getDefault()
        ).format(Date())

        setupNavigation()
        animatePageContent()
    }

    private fun animatePageContent() {
        val page = findViewById<View>(R.id.pageContent)

        page.animate().cancel()
        page.alpha = 0f
        page.translationX = 70f

        page.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(400L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    // ---------------------------------------------------------
    // BOTTOM NAVIGATION
    // ---------------------------------------------------------

    private fun setupNavigation() {

        findViewById<LinearLayout>(R.id.navHome).isSelected = true

        findViewById<LinearLayout>(R.id.navHome)
            .setOnClickListener {
                // Already on Home.
            }

        findViewById<LinearLayout>(R.id.navControl)
            .setOnClickListener {
                PageNavigation.open(
                    this,
                    ControlActivity::class.java
                )
            }

        findViewById<LinearLayout>(R.id.navSchedule)
            .setOnClickListener {
                PageNavigation.open(
                    this,
                    ScheduleActivity::class.java
                )
            }

        findViewById<LinearLayout>(R.id.navSettings)
            .setOnClickListener {
                PageNavigation.open(
                    this,
                    SettingsActivity::class.java
                )
            }
    }
}
