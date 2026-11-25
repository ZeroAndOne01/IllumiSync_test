
package com.example.illumisync_test

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val prefs by lazy {
        getSharedPreferences("IllumiSyncAccounts", Context.MODE_PRIVATE)
    }

    private val dark = Color.rgb(35, 42, 45)
    private val backgroundColor = Color.rgb(245, 243, 239)
    private val secondary = Color.rgb(120, 125, 125)
    private val orange = Color.rgb(225, 139, 65)

    companion object {
        const val EXTRA_IS_ADMIN = "isAdmin"
        const val EXTRA_USERNAME = "username"

        private const val ADMIN_USERNAME = "admin"
        private const val ADMIN_PASSWORD = "Admin@123"

        fun logout(context: Context) {
            context.getSharedPreferences(
                "IllumiSyncAccounts",
                Context.MODE_PRIVATE
            ).edit().remove("loggedInUser").apply()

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

        val loggedInUser = prefs.getString("loggedInUser", null)

        if (loggedInUser != null) {
            showMainScreen()
        } else {
            showLoginScreen()
        }
    }

    override fun onResume() {
        super.onResume()

        if (prefs.getString("loggedInUser", null) != null && isTaskRoot) {
            animatePageContent()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        if (prefs.getString("loggedInUser", null) != null) {
            animatePageContent()
        }
    }

    // ---------------------------------------------------------
    // DEFAULT ADMIN ACCOUNT
    // ---------------------------------------------------------

    private fun createDefaultAdmin() {
        val adminKey = "account_$ADMIN_USERNAME"

        if (!prefs.contains(adminKey)) {
            prefs.edit()
                .putString(adminKey, hashPassword(ADMIN_PASSWORD))
                .apply()
        }
    }

    // ---------------------------------------------------------
    // LOGIN SCREEN
    // ---------------------------------------------------------

    private fun showLoginScreen() {
        val root = createAuthLayout()

        addAuthText(
            root,
            "Welcome to IllumiSync",
            27f,
            dark,
            true
        )

        addAuthText(
            root,
            "Sign in to control your smart blinds and lights.",
            14f,
            secondary
        )

        val usernameInput = createInput(
            "Username",
            InputType.TYPE_CLASS_TEXT
        )

        val passwordInput = createInput(
            "Password",
            InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        )

        root.addView(usernameInput)
        root.addView(passwordInput)

        val loginButton = createAuthButton("Login", orange)

        root.addView(loginButton)

        loginButton.setOnClickListener {
            val username = usernameInput.text.toString()
                .trim()
                .lowercase(Locale.ROOT)

            val password = passwordInput.text.toString()

            if (username.isEmpty() || password.isEmpty()) {
                showToast("Please enter your username and password.")
                return@setOnClickListener
            }

            val savedPassword = prefs.getString(
                "account_$username",
                null
            )

            if (savedPassword == hashPassword(password)) {
                prefs.edit()
                    .putString("loggedInUser", username)
                    .apply()

                showToast("Login successful!")
                showMainScreen()
            } else {
                showToast("Incorrect username or password.")
            }
        }

        val registerButton = createAuthButton(
            "Create an Account",
            dark
        )

        root.addView(registerButton)

        registerButton.setOnClickListener {
            showRegisterScreen()
        }

        setContentView(root)
    }

    // ---------------------------------------------------------
    // REGISTRATION SCREEN
    // ---------------------------------------------------------

    private fun showRegisterScreen() {
        val root = createAuthLayout()

        addAuthText(
            root,
            "Create Account",
            27f,
            dark,
            true
        )

        addAuthText(
            root,
            "Register to start using IllumiSync.",
            14f,
            secondary
        )

        val usernameInput = createInput(
            "Choose a username",
            InputType.TYPE_CLASS_TEXT
        )

        val passwordInput = createInput(
            "Create a password",
            InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        )

        val confirmPasswordInput = createInput(
            "Confirm password",
            InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        )

        root.addView(usernameInput)
        root.addView(passwordInput)
        root.addView(confirmPasswordInput)

        addAuthText(
            root,
            "New accounts are registered as regular users.",
            12f,
            secondary
        )

        val registerButton = createAuthButton(
            "Register",
            orange
        )

        root.addView(registerButton)

        registerButton.setOnClickListener {
            val username = usernameInput.text.toString()
                .trim()
                .lowercase(Locale.ROOT)

            val password = passwordInput.text.toString()
            val confirmPassword = confirmPasswordInput.text.toString()

            when {
                username.length < 3 -> {
                    showToast("Username must contain at least 3 characters.")
                }

                username == ADMIN_USERNAME -> {
                    showToast("That username is reserved.")
                }

                password.length < 6 -> {
                    showToast("Password must contain at least 6 characters.")
                }

                password != confirmPassword -> {
                    showToast("Passwords do not match.")
                }

                prefs.contains("account_$username") -> {
                    showToast("Username already exists.")
                }

                else -> {
                    prefs.edit()
                        .putString(
                            "account_$username",
                            hashPassword(password)
                        )
                        .apply()

                    showToast("Registration successful!")
                    showLoginScreen()
                }
            }
        }

        val backButton = createAuthButton(
            "Back to Login",
            dark
        )

        root.addView(backButton)

        backButton.setOnClickListener {
            showLoginScreen()
        }

        setContentView(root)
    }

    // ---------------------------------------------------------
    // AUTHENTICATION UI HELPERS
    // ---------------------------------------------------------

    private fun createAuthLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28.dp(), 32.dp(), 28.dp(), 32.dp())
            setBackgroundColor(backgroundColor)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
    }

    private fun addAuthText(
        root: LinearLayout,
        message: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) {
        val textView = TextView(this).apply {
            text = message
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) {
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            setPadding(0, 8.dp(), 0, 8.dp())
        }

        root.addView(
            textView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun createInput(
        hintText: String,
        inputTypeValue: Int
    ): EditText {
        return EditText(this).apply {
            hint = hintText
            inputType = inputTypeValue
            textSize = 15f

            setSingleLine(true)

            setTextColor(dark)
            setHintTextColor(secondary)
            setPadding(16.dp(), 12.dp(), 16.dp(), 12.dp())

            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 14.dp().toFloat()
                setStroke(1, Color.rgb(225, 225, 225))
            }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                54.dp()
            ).apply {
                topMargin = 12.dp()
            }
        }
    }

    private fun createAuthButton(
        buttonText: String,
        buttonColor: Int
    ): Button {
        return Button(this).apply {
            text = buttonText
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)

            background = GradientDrawable().apply {
                setColor(buttonColor)
                cornerRadius = 14.dp().toFloat()
            }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                52.dp()
            ).apply {
                topMargin = 16.dp()
            }
        }
    }

    // ---------------------------------------------------------
    // PASSWORD HASHING
    // ---------------------------------------------------------

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest
            .getInstance("SHA-256")
            .digest(password.toByteArray())

        return bytes.joinToString("") {
            "%02x".format(it)
        }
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
                navigateTo(ControlActivity::class.java)
            }

        findViewById<LinearLayout>(R.id.navSchedule)
            .setOnClickListener {
                navigateTo(ScheduleActivity::class.java)
            }

        findViewById<LinearLayout>(R.id.navSettings)
            .setOnClickListener {
                val username = prefs.getString(
                    "loggedInUser",
                    "user"
                ) ?: "user"

                val intent = Intent(
                    this,
                    SettingsActivity::class.java
                ).apply {
                    putExtra(
                        EXTRA_IS_ADMIN,
                        username == ADMIN_USERNAME
                    )

                    putExtra(EXTRA_USERNAME, username)
                }

                startActivity(intent)
                overridePendingTransition(0, 0)
            }
    }

    private fun navigateTo(destination: Class<*>) {
        startActivity(Intent(this, destination))
        overridePendingTransition(0, 0)
    }

    // ---------------------------------------------------------
    // GENERAL HELPERS
    // ---------------------------------------------------------

    private fun showToast(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun Int.dp(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }
}
