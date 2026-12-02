package com.example.flutter_devices_app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Lectura de los sensores reales del dispositivo para FitPulse.
 *
 * - Podómetro (TYPE_STEP_COUNTER): contador de pasos del sistema desde el último
 *   reinicio. Se guarda el último valor leído para enviar a la API solo los
 *   pasos nuevos.
 * - Ritmo cardíaco (TYPE_HEART_RATE): solo en relojes que lo tienen y con el
 *   permiso BODY_SENSORS.
 * - Acelerómetro: intensidad de movimiento (desviación de la aceleración) entre
 *   una lectura y la siguiente.
 * - Batería: porcentaje real del dispositivo.
 *
 * Flutter lo usa por el canal "fitpulse/sensors" (ver MainActivity).
 */
class SensorBridge(private val context: Context) : SensorEventListener {

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val prefs = context.getSharedPreferences("fitpulse_sensors", Context.MODE_PRIVATE)

    private var stepCounter: Float? = null
    private var heartRate: Int? = null
    private var heartRateAt = 0L

    // Estadísticas del acelerómetro desde la última lectura.
    private var samples = 0
    private var sum = 0.0
    private var sumSquares = 0.0

    fun available(): Map<String, Boolean> = mapOf(
        "steps" to (manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null),
        "heartRate" to (manager.getDefaultSensor(Sensor.TYPE_HEART_RATE) != null),
        "accelerometer" to (manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null),
    )

    fun permissionGranted(permission: String): Boolean =
        Build.VERSION.SDK_INT < 23 ||
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** Permisos de Android que corresponden a cada clave que pide Flutter. */
    fun permissionsFor(keys: List<String>): List<String> = keys.mapNotNull { key ->
        when (key) {
            "activity" -> if (Build.VERSION.SDK_INT >= 29) Manifest.permission.ACTIVITY_RECOGNITION else null
            "body" -> Manifest.permission.BODY_SENSORS
            "notifications" -> if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
            else -> null
        }
    }.filter { !permissionGranted(it) }

    /** Registra los sensores disponibles. Se vuelve a llamar al conceder permisos. */
    fun start() {
        manager.unregisterListener(this)
        val activityOk = Build.VERSION.SDK_INT < 29 || permissionGranted(Manifest.permission.ACTIVITY_RECOGNITION)
        if (activityOk) {
            manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        if (permissionGranted(Manifest.permission.BODY_SENSORS)) {
            manager.getDefaultSensor(Sensor.TYPE_HEART_RATE)?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        manager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> stepCounter = event.values[0]
            Sensor.TYPE_HEART_RATE -> {
                val bpm = event.values[0].toInt()
                // El sensor manda 0 mientras no detecta pulso.
                if (bpm in 25..250) {
                    heartRate = bpm
                    heartRateAt = System.currentTimeMillis()
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0].toDouble()
                val y = event.values[1].toDouble()
                val z = event.values[2].toDouble()
                val magnitude = sqrt(x * x + y * y + z * z)
                samples++
                sum += magnitude
                sumSquares += magnitude * magnitude
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /**
     * Lectura actual. Solo incluye los valores que de verdad se midieron:
     * steps (pasos nuevos), heartRate, movement (0..1) y battery.
     */
    fun snapshot(): Map<String, Any> {
        val out = HashMap<String, Any>()

        stepCounter?.let { counter ->
            val current = counter.toLong()
            val last = prefs.getLong("last_step_counter", -1L)
            val delta = when {
                last < 0L -> 0L          // primera lectura: solo se guarda la base
                current < last -> current // el teléfono se reinició
                else -> current - last
            }
            prefs.edit().putLong("last_step_counter", current).apply()
            out["steps"] = delta.coerceAtMost(100000L).toInt()
        }

        val hr = heartRate
        if (hr != null && System.currentTimeMillis() - heartRateAt < 60_000L) {
            out["heartRate"] = hr
        }

        if (samples > 1) {
            val mean = sum / samples
            val variance = max(0.0, sumSquares / samples - mean * mean)
            out["movement"] = (sqrt(variance) / 4.0).coerceIn(0.0, 1.0)
            samples = 0
            sum = 0.0
            sumSquares = 0.0
        }

        val battery = (context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (battery in 0..100) out["battery"] = battery

        return out
    }
}
