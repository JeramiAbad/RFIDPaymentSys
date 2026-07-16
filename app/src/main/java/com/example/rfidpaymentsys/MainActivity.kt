package com.example.rfidpaymentsys

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.example.rfidpaymentsys.data.database.AppDatabase
import com.example.rfidpaymentsys.data.repository.UserRepository
import com.example.rfidpaymentsys.serial.UsbSerialManager
import com.example.rfidpaymentsys.ui.screens.AdminScreen
import com.example.rfidpaymentsys.ui.screens.HomeScreen
import com.example.rfidpaymentsys.ui.theme.RFIDPaymentSysTheme
import com.example.rfidpaymentsys.viewmodel.MainViewModel
import com.example.rfidpaymentsys.viewmodel.MainViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val database by lazy { AppDatabase.getDatabase(this) }
    private val repository by lazy { UserRepository(database.userDao(), database.transactionDao()) }
    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory(repository)
    }
    private lateinit var usbSerialManager: UsbSerialManager
    private val actionUsbPermission = "com.example.rfidpaymentsys.USB_PERMISSION"
    private var isReceiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        usbSerialManager = UsbSerialManager(this, { connected ->
            runOnUiThread { viewModel.updateConnectionStatus(connected) }
        }) { data ->
            runOnUiThread { viewModel.onUidScanned(data) }
        }

        // Send response to Arduino on background thread
        viewModel.onResponseToArduino = { response ->
            lifecycleScope.launch(Dispatchers.IO) {
                usbSerialManager.writeData(response)
            }
        }

        viewModel.onConnectRequested = {
            requestUsbPermission()
        }

        enableEdgeToEdge()
        setContent {
            RFIDPaymentSysTheme {
                when (viewModel.currentScreen) {
                    "HOME" -> HomeScreen(viewModel = viewModel)
                    "ADMIN" -> AdminScreen(viewModel = viewModel)
                }
            }
        }
    }

    private fun requestUsbPermission() {
        try {
            viewModel.adminStatus = "Searching for Arduino..."
            val manager = getSystemService(USB_SERVICE) as UsbManager
            val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
            
            if (availableDrivers.isEmpty()) {
                viewModel.updateConnectionStatus(false)
                viewModel.adminStatus = "No Arduino found"
                return
            }

            val driver = availableDrivers[0]
            val device = driver.device

            if (manager.hasPermission(device)) {
                viewModel.adminStatus = "Opening Connection..."
                usbSerialManager.openConnection()
            } else {
                viewModel.adminStatus = "Requesting USB Permission..."
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val permissionIntent = PendingIntent.getBroadcast(this, 0, Intent(actionUsbPermission), flags)
                
                // Only register if not already registered
                if (!isReceiverRegistered) {
                    val filter = IntentFilter(actionUsbPermission)
                    ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    isReceiverRegistered = true
                }
                
                manager.requestPermission(device, permissionIntent)
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error searching for Arduino", e)
            viewModel.adminStatus = "Search error: ${e.message}"
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (actionUsbPermission == intent.action) {
                synchronized(this) {
                    val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        device?.apply { usbSerialManager.openConnection() }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Try auto-connect if permission is already there
        val manager = getSystemService(USB_SERVICE) as UsbManager
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
        if (drivers.isNotEmpty() && manager.hasPermission(drivers[0].device)) {
            usbSerialManager.openConnection()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        usbSerialManager.closeConnection()
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(usbReceiver)
                isReceiverRegistered = false
            } catch (_: Exception) {}
        }
    }
}
