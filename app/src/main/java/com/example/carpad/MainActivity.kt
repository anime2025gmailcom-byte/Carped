package com.example.carpad

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var pad: GamepadHid
    private lateinit var status: TextView

    // बटन के इंडेक्स
    private val SQUARE = 0
    private val CROSS = 1
    private val CIRCLE = 2
    private val TRIANGLE = 3
    private val L1 = 4
    private val R1 = 5
    private val L2B = 6
    private val R2B = 7
    private val CREATE = 8
    private val OPTIONS = 9
    private val PS = 12
    private val TOUCH = 13

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        status = findViewById(R.id.status)

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE),
                1
            )
        }

        pad = GamepadHid(this) { msg -> runOnUiThread { status.text = msg } }
        pad.start()

        hold(R.id.btnSquare, SQUARE)
        hold(R.id.btnCross, CROSS)
        hold(R.id.btnCircle, CIRCLE)
        hold(R.id.btnTriangle, TRIANGLE)
        hold(R.id.btnL1, L1)
        hold(R.id.btnR1, R1)
        hold(R.id.btnCreate, CREATE)
        hold(R.id.btnOptions, OPTIONS)
        hold(R.id.btnPs, PS)
        hold(R.id.btnTouch, TOUCH)

        // L2 और R2 ट्रिगर भी हैं और बटन भी
        trigger(R.id.btnL2, L2B) { v -> pad.l2 = v }
        trigger(R.id.btnR2, R2B) { v -> pad.r2 = v }

        // D-pad
        dpad(R.id.btnUp, 0)
        dpad(R.id.btnRight, 2)
        dpad(R.id.btnDown, 4)
        dpad(R.id.btnLeft, 6)

        // जॉयस्टिक
        findViewById<StickView>(R.id.leftStick).onMove = { x, y ->
            pad.lx = x; pad.ly = y; pad.send()
        }
        findViewById<StickView>(R.id.rightStick).onMove = { x, y ->
            pad.rx = x; pad.ry = y; pad.send()
        }

        findViewById<Button>(R.id.btnConnect).setOnClickListener { showDevices() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun hold(id: Int, index: Int) {
        findViewById<View>(id).setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> pad.setButton(index, true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pad.setButton(index, false)
            }
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun trigger(id: Int, index: Int, set: (Int) -> Unit) {
        findViewById<View>(id).setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { set(255); pad.setButton(index, true) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { set(0); pad.setButton(index, false) }
            }
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun dpad(id: Int, value: Int) {
        findViewById<View>(id).setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> pad.setHat(value)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pad.setHat(8)
            }
            true
        }
    }

    @SuppressLint("MissingPermission")
    private fun showDevices() {
        val devices = pad.bondedDevices()
        if (devices.isEmpty()) {
            status.text = "पहले फ़ोन की ब्लूटूथ सेटिंग से टीवी को पेयर कीजिए"
            return
        }
        val names = devices.map { it.name ?: it.address }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("टीवी चुनिए")
            .setItems(names) { _, i -> pad.connectTo(devices[i]) }
            .show()
    }

    override fun onDestroy() {
        pad.stop()
        super.onDestroy()
    }
}
