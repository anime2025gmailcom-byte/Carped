package com.example.carpad

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import java.util.concurrent.Executors

@SuppressLint("MissingPermission")
class GamepadHid(private val context: Context, private val onState: (String) -> Unit) {

    private var hid: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private val adapter = BluetoothAdapter.getDefaultAdapter()

    @Volatile var buttons: Int = 0
    @Volatile var lx: Int = 128
    @Volatile var ly: Int = 128
    @Volatile var rx: Int = 128
    @Volatile var ry: Int = 128
    @Volatile var l2: Int = 0
    @Volatile var r2: Int = 0
    @Volatile var hat: Int = 8   // 8 = कुछ नहीं दबा

    private val descriptor = byteArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01,
        0x85.toByte(), 0x01,
        // चार एक्सिस: बायाँ X, Y और दायाँ X, Y
        0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35,
        0x15, 0x00, 0x26, 0xFF.toByte(), 0x00, 0x75, 0x08, 0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // हैट स्विच (D-pad)
        0x09, 0x39, 0x15, 0x00, 0x25, 0x07, 0x35, 0x00, 0x46, 0x3B, 0x01,
        0x65, 0x14, 0x75, 0x04, 0x95.toByte(), 0x01, 0x81.toByte(), 0x42,
        // 4 बिट पैडिंग
        0x75, 0x04, 0x95.toByte(), 0x01, 0x81.toByte(), 0x03,
        // 14 बटन
        0x05, 0x09, 0x19, 0x01, 0x29, 0x0E,
        0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95.toByte(), 0x0E,
        0x81.toByte(), 0x02,
        // 2 बिट पैडिंग
        0x75, 0x02, 0x95.toByte(), 0x01, 0x81.toByte(), 0x03,
        // दो ट्रिगर L2 और R2
        0x05, 0x01, 0x09, 0x33, 0x09, 0x34,
        0x15, 0x00, 0x26, 0xFF.toByte(), 0x00, 0x75, 0x08, 0x95.toByte(), 0x02,
        0x81.toByte(), 0x02,
        0xC0.toByte()
    )

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            onState(if (registered) "रजिस्टर हो गया, अब टीवी से जोड़िए" else "रजिस्टर नहीं हुआ")
        }
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            if (state == BluetoothProfile.STATE_CONNECTED) {
                host = device
                onState("जुड़ गया: ${device.name}")
            } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                host = null
                onState("कनेक्शन टूट गया")
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            hid = proxy as BluetoothHidDevice
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "Wireless Controller", "Gamepad", "CarPad",
                BluetoothHidDevice.SUBCLASS1_COMBO, descriptor
            )
            hid?.registerApp(sdp, null, null, Executors.newSingleThreadExecutor(), callback)
        }
        override fun onServiceDisconnected(profile: Int) { hid = null }
    }

    fun start() {
        adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
    }

    fun stop() {
        hid?.unregisterApp()
        adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
    }

    fun connectTo(device: BluetoothDevice) { hid?.connect(device) }

    fun bondedDevices(): List<BluetoothDevice> = adapter.bondedDevices.toList()

    fun send() {
        val h = host ?: return
        val b = buttons
        val data = byteArrayOf(
            lx.toByte(), ly.toByte(), rx.toByte(), ry.toByte(),
            ((hat and 0x0F)).toByte(),
            (b and 0xFF).toByte(),
            ((b shr 8) and 0x3F).toByte(),
            l2.toByte(), r2.toByte()
        )
        hid?.sendReport(h, 1, data)
    }

    fun setButton(index: Int, pressed: Boolean) {
        buttons = if (pressed) buttons or (1 shl index) else buttons and (1 shl index).inv()
        send()
    }

    // D-pad: 0 ऊपर, 2 दायाँ, 4 नीचे, 6 बायाँ, 8 कुछ नहीं
    fun setHat(value: Int) { hat = value; send() }
}
