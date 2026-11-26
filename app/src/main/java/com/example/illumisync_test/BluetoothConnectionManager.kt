
package com.example.illumisync_test

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.UUID

object BluetoothConnectionManager {

    private const val DEVICE_NAME = "IllumiSync"

    private val SPP_UUID = UUID.fromString(
        "00001101-0000-1000-8000-00805F9B34FB"
    )

    var socket: BluetoothSocket? = null
        private set

    val isConnected: Boolean
        get() = try {
            socket?.isConnected == true
        } catch (_: SecurityException) {
            false
        }

    fun hasConnectPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
    }

    fun connect(context: Context): Boolean {
        if (!hasConnectPermission(context)) return false

        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
                ?: return false

            if (!adapter.isEnabled) return false

            val device = adapter.bondedDevices.firstOrNull {
                it.name == DEVICE_NAME
            } ?: return false

            adapter.cancelDiscovery()

            val newSocket =
                device.createRfcommSocketToServiceRecord(SPP_UUID)

            newSocket.connect()

            try {
                socket?.close()
            } catch (_: IOException) {
            }

            socket = newSocket
            true

        } catch (_: IOException) {
            disconnect()
            false
        } catch (_: SecurityException) {
            disconnect()
            false
        }
    }

    fun sendCommand(command: String): Boolean {
        return try {
            val output = socket?.outputStream ?: return false
            output.write(command.toByteArray(Charsets.UTF_8))
            output.flush()
            true
        } catch (_: IOException) {
            disconnect()
            false
        }
    }

    fun disconnect() {
        try {
            socket?.close()
        } catch (_: IOException) {
        } catch (_: SecurityException) {
        }

        socket = null
    }
}
