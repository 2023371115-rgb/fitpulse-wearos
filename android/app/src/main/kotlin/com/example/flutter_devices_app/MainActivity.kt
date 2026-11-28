package com.example.flutter_devices_app

import android.content.pm.PackageManager
import android.os.Build
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterFragmentActivity() {
    private val sensors by lazy { SensorBridge(applicationContext) }
    private var pendingPermission: MethodChannel.Result? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        // Sensores reales del reloj (lib/sensors/watch_sensors.dart):
        // ritmo cardíaco, podómetro, acelerómetro y batería.
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "fitpulse/sensors").setMethodCallHandler { call, result ->
            when (call.method) {
                "available" -> result.success(sensors.available())
                "snapshot" -> result.success(sensors.snapshot())
                "requestPermissions" -> {
                    val keys = (call.arguments as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val missing = sensors.permissionsFor(keys)
                    if (missing.isEmpty() || Build.VERSION.SDK_INT < 23) {
                        sensors.start()
                        result.success(true)
                    } else if (pendingPermission != null) {
                        result.success(false)
                    } else if (Build.VERSION.SDK_INT >= 23) {
                        pendingPermission = result
                        requestPermissions(missing.toTypedArray(), PERMISSIONS_REQUEST)
                    }
                }
                else -> result.notImplemented()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != PERMISSIONS_REQUEST) return
        sensors.start()
        pendingPermission?.success(grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED })
        pendingPermission = null
    }

    override fun onResume() {
        super.onResume()
        sensors.start()
    }

    override fun onPause() {
        sensors.stop()
        super.onPause()
    }

    companion object {
        private const val PERMISSIONS_REQUEST = 4711
    }
}
