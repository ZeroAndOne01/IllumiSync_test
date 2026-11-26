package com.example.illumisync_test

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class MainActivity : AppCompatActivity() {

    private lateinit var connectionStatus: TextView
    private lateinit var connectButton: Button
    private lateinit var connectionProgress: ProgressBar

    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        public const val TAG = "IllumiSync"

        // Must exactly match SerialBT.begin("IllumiSync") on the ESP32 side.
        private const val DEVICE_NAME = "IllumiSync"
        private val SPP_UUID: UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private const val PERMISSION_REQUEST_CODE = 100
        private const val CONNECT_TIMEOUT_MS = 5000L

        const val EXTRA_IS_ADMIN = "isAdmin"
        const val EXTRA_USERNAME = "username"

        private const val ADMIN_USERNAME = "admin"
        private const val ADMIN_PASSWORD = "Admin@123"

        // Remembers connection until the app process is terminated.
        var hasConnectedThisSession = false
            private set

        // ---- Shared Bluetooth state (survives Activity re-creation) ----
        private var bluetoothSocket: BluetoothSocket? = null
        public var outputStream: OutputStream? = null
        public var inputStream: InputStream? = null

        @Volatile
        public var isConnected = false
            private set

        /** Other screens can set this to receive text sent by the ESP32. */
        @Volatile
        var onDataReceived: ((String) -> Unit)? = null

        /**
         * Send a command to the ESP32 from anywhere in the app,
         * e.g. MainActivity.sendCommand("1").
         * Returns true if it was written successfully.
         */
        fun sendCommand(command: String): Boolean {
            val out = outputStream
            if (!isConnected || out == null) return false
            return try {
                out.write(command.toByteArray())
                out.flush()
                true
            } catch (e: IOException) {
                Log.e(TAG, "Error sending command", e)
                false
            }
        }

        /** Closes the Bluetooth link and forgets the session connection. */
        fun disconnect() {
            isConnected = false
            hasConnectedThisSession = false
            try {
                outputStream?.close()
                inputStream?.close()
                bluetoothSocket?.close()
            } catch (e: IOException) {
                Log.e(TAG, "Error closing socket", e)
            }
            outputStream = null
            inputStream = null
            bluetoothSocket = null
        }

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

        if (hasConnectedThisSession && isConnected) {
            showMainScreen()
        } else {
            showConnectionScreen()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
        // The socket is intentionally NOT closed here so the connection
        // stays alive while the user moves between screens / logs out.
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
            checkPermissionsAndConnect()
        }
    }

    // ---------------------------------------------------------
    // BLUETOOTH PERMISSIONS
    // ---------------------------------------------------------

    private fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    private fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(this, it) ==
                PackageManager.PERMISSION_GRANTED
    }

    private fun checkPermissionsAndConnect() {
        if (hasPermissions()) {
            connectToEsp32()
        } else {
            ActivityCompat.requestPermissions(
                this,
                requiredPermissions(),
                PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            ) {
                connectToEsp32()
            } else {
                showConnectionFailed("Bluetooth permissions denied")
            }
        }
    }

    // ---------------------------------------------------------
    // BLUETOOTH CONNECTION (5 second timeout)
    // ---------------------------------------------------------

    @SuppressLint("MissingPermission")
    private fun findPairedDevice(adapter: BluetoothAdapter): BluetoothDevice? {
        return adapter.bondedDevices?.firstOrNull { it.name == DEVICE_NAME }
    }

    @SuppressLint("MissingPermission")
    private fun connectToEsp32() {
        val bluetoothManager =
            getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter

        if (adapter == null) {
            showConnectionFailed("Bluetooth not supported on this device")
            return
        }

        if (!adapter.isEnabled) {
            showConnectionFailed("Please turn on Bluetooth and try again")
            return
        }

        val device = findPairedDevice(adapter)
        if (device == null) {
            showConnectionFailed(
                "\"$DEVICE_NAME\" is not paired. Pair it in your phone's Bluetooth settings first."
            )
            return
        }

        // UI: connecting state
        connectButton.isEnabled = false
        connectionProgress.visibility = View.VISIBLE
        connectionStatus.text = "Connecting to $DEVICE_NAME..."

        val socketRef = AtomicReference<BluetoothSocket?>(null)
        val timedOut = AtomicBoolean(false)

        // After 5 seconds, close the socket. This makes the blocking
        // socket.connect() call below throw an IOException immediately.
        val timeoutRunnable = Runnable {
            timedOut.set(true)
            try {
                socketRef.get()?.close()
            } catch (e: IOException) {
                Log.e(TAG, "Error closing socket on timeout", e)
            }
        }
        mainHandler.postDelayed(timeoutRunnable, CONNECT_TIMEOUT_MS)

        Thread {
            try {
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socketRef.set(socket)

                // If the timeout already fired before the socket existed
                if (timedOut.get()) {
                    socket.close()
                    throw IOException("Connection timed out")
                }

                adapter.cancelDiscovery()
                socket.connect() // blocks; aborted by timeoutRunnable if > 5s

                if (timedOut.get()) {
                    socket.close()
                    throw IOException("Connection timed out")
                }

                mainHandler.removeCallbacks(timeoutRunnable)

                // Success: store shared connection state
                bluetoothSocket = socket
                outputStream = socket.outputStream
                inputStream = socket.inputStream
                isConnected = true
                hasConnectedThisSession = true

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread

                    connectionProgress.visibility = View.GONE
                    connectionStatus.text = "Connected successfully!"

                    Toast.makeText(
                        this,
                        "Successfully connected to IllumiSync!",
                        Toast.LENGTH_SHORT
                    ).show()

                    showMainScreen()
                }

                listenForData()

            } catch (e: IOException) {
                mainHandler.removeCallbacks(timeoutRunnable)
                Log.e(TAG, "Connection failed", e)

                try {
                    socketRef.get()?.close()
                } catch (_: IOException) {
                }

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    showConnectionFailed(
                        if (timedOut.get()) "Connection timed out" else null
                    )
                }
            }
        }.start()
    }

    /** Shows a failure message and stays on the connection screen. */
    private fun showConnectionFailed(reason: String? = null) {
        // Views only exist if the connection screen is showing.
        if (!::connectButton.isInitialized) return

        connectionProgress.visibility = View.GONE
        connectButton.isEnabled = true
        connectionStatus.text = "Failed to connect to IllumiSync"

        Toast.makeText(
            this,
            reason ?: "Failed to connect to IllumiSync",
            Toast.LENGTH_LONG
        ).show()
    }

    /** Runs on the connection thread after a successful connect. */
    private fun listenForData() {
        val buffer = ByteArray(1024)

        while (isConnected) {
            try {
                val bytes = inputStream?.read(buffer) ?: -1
                if (bytes > 0) {
                    val received = String(buffer, 0, bytes).trim()
                    Log.d(TAG, "Received: $received")
                    runOnUiThread { onDataReceived?.invoke(received) }
                } else if (bytes < 0) {
                    throw IOException("Stream closed")
                }
            } catch (e: IOException) {
                Log.e(TAG, "Connection lost", e)
                isConnected = false
                hasConnectedThisSession = false // next launch shows connect screen
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(
                            this,
                            "Connection to IllumiSync lost",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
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