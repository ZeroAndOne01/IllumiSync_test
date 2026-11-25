package com.example.illumisync_test

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.IOException
import java.util.TimeZone

class SettingsActivity : AppCompatActivity() {

    private lateinit var motorSpeedSeekBar: SeekBar
    private lateinit var motorSpeedText: TextView

    // Opens Android's file picker to choose where to save the CSV.
    private val createCsvDocument =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv")
        ) { uri: Uri? ->

            if (uri != null) {
                saveSampleCsv(uri)
            } else {
                Toast.makeText(
                    this,
                    "CSV download cancelled.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        motorSpeedSeekBar = findViewById(R.id.motorSpeedSeekBar)
        motorSpeedText = findViewById(R.id.motorSpeedText)

        // Retrieve the currently logged-in account.
        val prefs = getSharedPreferences(
            "IllumiSyncAccounts",
            MODE_PRIVATE
        )

        val username = prefs.getString("loggedInUser", "user") ?: "user"
        val isAdmin = username == "admin"

        // Display account information.
        findViewById<TextView>(R.id.accountUsername).text = username

        // Show or hide administrator panel.
        val adminPanel = findViewById<LinearLayout>(R.id.adminPanel)

        adminPanel.visibility = if (isAdmin) {
            LinearLayout.VISIBLE
        } else {
            LinearLayout.GONE
        }

        findViewById<LinearLayout>(R.id.navSettings).isSelected = true

        setupSettings()
        setupNavigation()

        // CSV download button.
        findViewById<Button>(R.id.downloadCsvButton)
            .setOnClickListener {

                if (isAdmin) {
                    createCsvDocument.launch(
                        "IllumiSync_System_Logs.csv"
                    )
                } else {
                    Toast.makeText(
                        this,
                        "Administrator access required.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

        // Logout button.
        findViewById<Button>(R.id.logoutButton)
            .setOnClickListener {
                MainActivity.logout(this)
            }

        // Same page entrance animation as MainActivity.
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

            Toast.makeText(
                this,
                "Sample CSV saved successfully!",
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Unable to save CSV: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ---------------------------------------------------------
    // SETTINGS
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

                Toast.makeText(
                    this,
                    "Schedule clearing is not connected yet.",
                    Toast.LENGTH_SHORT
                ).show()
            }

        findViewById<Button>(R.id.timezoneButton)
            .setOnClickListener {

                Toast.makeText(
                    this,
                    "Current timezone: ${TimeZone.getDefault().id}",
                    Toast.LENGTH_LONG
                ).show()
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
}