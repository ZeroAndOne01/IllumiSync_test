
package com.example.illumisync_test

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.TimeZone

class SettingsActivity : AppCompatActivity() {

    private lateinit var motorSpeedSeekBar: SeekBar
    private lateinit var motorSpeedText: TextView

    private val prefs by lazy {
        getSharedPreferences(
            "IllumiSyncAccounts",
            Context.MODE_PRIVATE
        )
    }

    private val dark = Color.rgb(35, 42, 45)
    private val backgroundColor = Color.rgb(245, 243, 239)
    private val secondary = Color.rgb(120, 125, 125)
    private val orange = Color.rgb(225, 139, 65)

    private val createCsvDocument =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv")
        ) { uri: Uri? ->
            if (uri != null) {
                saveSampleCsv(uri)
            } else {
                showToast("CSV download cancelled.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (SessionAuth.isLoggedIn) {
            showSettingsScreen()
        } else {
            showLoginScreen()
        }
    }

    // ---------------------------------------------------------
    // LOGIN
    // ---------------------------------------------------------

    private fun showLoginScreen() {
        val root = createAuthLayout()

        addAuthText(root, "Settings Login", 27f, dark, true)
        addAuthText(
            root,
            "Sign in to access your account settings.",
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
                SessionAuth.login(username)
                showToast("Login successful!")
                showSettingsScreen()
            } else {
                showToast("Incorrect username or password.")
            }
        }

        val registerButton =
            createAuthButton("Create an Account", dark)

        root.addView(registerButton)

        registerButton.setOnClickListener {
            showRegisterScreen()
        }

        setContentView(root)
    }

    // ---------------------------------------------------------
    // REGISTRATION
    // ---------------------------------------------------------

    private fun showRegisterScreen() {
        val root = createAuthLayout()

        addAuthText(root, "Create Account", 27f, dark, true)
        addAuthText(
            root,
            "Register to access IllumiSync settings.",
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

        val registerButton = createAuthButton("Register", orange)
        root.addView(registerButton)

        registerButton.setOnClickListener {
            val username = usernameInput.text.toString()
                .trim()
                .lowercase(Locale.ROOT)

            val password = passwordInput.text.toString()
            val confirmPassword =
                confirmPasswordInput.text.toString()

            when {
                username.length < 3 -> {
                    showToast(
                        "Username must contain at least 3 characters."
                    )
                }

                username == "admin" -> {
                    showToast("That username is reserved.")
                }

                password.length < 6 -> {
                    showToast(
                        "Password must contain at least 6 characters."
                    )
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

        val backButton = createAuthButton("Back to Login", dark)
        root.addView(backButton)

        backButton.setOnClickListener {
            showLoginScreen()
        }

        setContentView(root)
    }

    // ---------------------------------------------------------
    // SETTINGS SCREEN
    // ---------------------------------------------------------

    private fun showSettingsScreen() {
        setContentView(R.layout.activity_settings)

        motorSpeedSeekBar = findViewById(R.id.motorSpeedSeekBar)
        motorSpeedText = findViewById(R.id.motorSpeedText)

        val username = SessionAuth.loggedInUser ?: "user"

        findViewById<TextView>(R.id.accountUsername).text = username

        val adminPanel = findViewById<LinearLayout>(R.id.adminPanel)

        adminPanel.visibility =
            if (SessionAuth.isAdmin) View.VISIBLE else View.GONE

        findViewById<LinearLayout>(R.id.navSettings).isSelected = true

        setupSettings()
        setupNavigation()

        findViewById<Button>(R.id.downloadCsvButton)
            .setOnClickListener {
                if (SessionAuth.isAdmin) {
                    createCsvDocument.launch(
                        "IllumiSync_System_Logs.csv"
                    )
                } else {
                    showToast("Administrator access required.")
                }
            }

        findViewById<Button>(R.id.logoutButton)
            .setOnClickListener {
                MainActivity.logout(this)
            }

        PageNavigation.animatePageContent(this)
    }

    // ---------------------------------------------------------
    // CSV FILE GENERATION
    // ---------------------------------------------------------

    private fun saveSampleCsv(uri: Uri) {
        val csvContent = """
            Date,Time,Illuminance_Lux,Target_Lux,Blind_Position,Motor_PWM,Operating_Mode,Connection_Status
            2026-11-24,08:00:00,350,400,50,128,AUTO,Sample
            2026-11-24,09:00:00,420,400,45,140,AUTO,Sample
            2026-11-24,10:00:00,500,400,35,160,AUTO,Sample
            2026-11-24,11:00:00,380,400,50,128,MANUAL,Sample
            2026-11-24,12:00:00,300,400,60,100,MANUAL,Sample
        """.trimIndent()

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(
                    csvContent.toByteArray(Charsets.UTF_8)
                )
                outputStream.flush()
            } ?: throw IOException("Unable to open the selected file.")

            showToast("Sample CSV saved successfully!")

        } catch (e: Exception) {
            showToast("Unable to save CSV: ${e.message}")
        }
    }

    // ---------------------------------------------------------
    // SETTINGS CONTROLS
    // ---------------------------------------------------------

    private fun setupSettings() {
        motorSpeedSeekBar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    motorSpeedText.text = "Motor Speed: $progress%"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            }
        )

        findViewById<Button>(R.id.clearSchedulesButton)
            .setOnClickListener {
                showToast(
                    "Schedule clearing is not connected yet."
                )
            }

        findViewById<Button>(R.id.timezoneButton)
            .setOnClickListener {
                showToast(
                    "Current timezone: ${TimeZone.getDefault().id}"
                )
            }
    }

    // ---------------------------------------------------------
    // BOTTOM NAVIGATION
    // ---------------------------------------------------------

    private fun setupNavigation() {
        findViewById<LinearLayout>(R.id.navHome)
            .setOnClickListener {
                PageNavigation.open(this, MainActivity::class.java)
            }

        findViewById<LinearLayout>(R.id.navControl)
            .setOnClickListener {
                PageNavigation.open(this, ControlActivity::class.java)
            }

        findViewById<LinearLayout>(R.id.navSchedule)
            .setOnClickListener {
                PageNavigation.open(this, ScheduleActivity::class.java)
            }

        findViewById<LinearLayout>(R.id.navSettings)
            .setOnClickListener {
                // Already on Settings.
            }
    }

    // ---------------------------------------------------------
    // AUTHENTICATION HELPERS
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
                setTypeface(null, Typeface.BOLD)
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

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest
            .getInstance("SHA-256")
            .digest(password.toByteArray())

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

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
