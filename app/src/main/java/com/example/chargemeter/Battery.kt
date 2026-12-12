package com.example.chargemeter

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.abs

data class Reading(val level: Int, val charging: Boolean, val mA: Int, val volts: Double, val watts: Double)

object Battery {
    fun read(c: Context): Reading {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        val mv = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val raw = abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
        val ma = if (raw > 20000) raw / 1000 else raw
        val volts = mv / 1000.0
        return Reading(level * 100 / scale, charging, ma, volts, ma * volts / 1000.0)
    }
}
