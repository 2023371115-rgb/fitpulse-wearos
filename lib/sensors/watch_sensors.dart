import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

/// Sensores reales del reloj por el canal `fitpulse/sensors`
/// (android/.../SensorBridge.kt): ritmo cardíaco, podómetro, acelerómetro y
/// batería.
///
/// En web, en las pruebas o en un reloj sin esos sensores devuelve vacío y el
/// dashboard usa valores simulados.
class WatchSensors {
  WatchSensors._();

  static const _channel = MethodChannel('fitpulse/sensors');

  static bool get supported => !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  /// Pide los permisos de Android: `body` (pulso) y `activity` (podómetro).
  static Future<bool> requestPermissions() async {
    if (!supported) return false;
    try {
      return await _channel.invokeMethod<bool>('requestPermissions', const ['body', 'activity']) ?? false;
    } on MissingPluginException {
      return false;
    } on PlatformException {
      return false;
    }
  }

  /// Lectura actual con solo lo que se midió de verdad:
  /// `heartRate`, `steps` (pasos nuevos), `movement` (0..1) y `battery`.
  static Future<WatchReading?> read() async {
    if (!supported) return null;
    try {
      final m = await _channel.invokeMapMethod<String, Object?>('snapshot');
      if (m == null) return null;
      return WatchReading(
        heartRate: (m['heartRate'] as num?)?.toInt(),
        steps: (m['steps'] as num?)?.toInt(),
        movement: (m['movement'] as num?)?.toDouble(),
        battery: (m['battery'] as num?)?.toInt(),
      );
    } on MissingPluginException {
      return null;
    } on PlatformException {
      return null;
    }
  }
}

class WatchReading {
  const WatchReading({this.heartRate, this.steps, this.movement, this.battery});

  final int? heartRate;
  final int? steps;
  final double? movement;
  final int? battery;

  /// Hay pulso o podómetro reales (la batería sola no cuenta como lectura).
  bool get hasSensorData => heartRate != null || steps != null;
}
