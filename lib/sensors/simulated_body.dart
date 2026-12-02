import 'dart:math';

/// Simulación realista de los sensores cuando el reloj (o el emulador) no
/// tiene pulso ni podómetro.
///
/// Avanza un segundo por cada [tick]:
/// - Alterna ratos en reposo (30–90 s) y caminando (40–150 s).
/// - Caminando suma los pasos de uno en uno, a unos 100–110 pasos por minuto.
/// - El pulso se mueve como mucho 1–2 bpm por segundo hacia su objetivo
///   (~70 en reposo, ~95–105 caminando): sin saltos bruscos.
/// - SpO₂ y temperatura cambian muy despacio dentro de rangos normales.
class SimulatedBody {
  SimulatedBody([Random? random]) : _r = random ?? Random();

  final Random _r;

  bool walking = false;
  int _phaseLeft = 20;
  double _cadence = 1.75; // pasos por segundo
  double _stepFraction = 0;

  double _hr = 71;
  double _restingHr = 69 + 4 * Random().nextDouble();
  double _spo2 = 97.6;
  double _temp = 36.55;

  int get heartRate => _hr.round();
  int get spo2 => _spo2.round().clamp(95, 99);
  double get temperature => double.parse(_temp.toStringAsFixed(1));

  /// Avanza un segundo y devuelve los pasos dados en ese segundo (0, 1 o 2).
  int tick() {
    if (--_phaseLeft <= 0) {
      walking = !walking;
      _phaseLeft = walking ? 40 + _r.nextInt(110) : 30 + _r.nextInt(60);
      _cadence = 1.65 + _r.nextDouble() * 0.2;
    }

    var steps = 0;
    if (walking) {
      _stepFraction += _cadence;
      steps = _stepFraction.floor();
      _stepFraction -= steps;
    }

    // Pulso: se acerca poco a poco al objetivo, con un poco de ruido.
    final target = walking ? _restingHr + 26 + 6 * sin(_phaseLeft / 15) : _restingHr;
    final diff = target - _hr;
    _hr += diff.clamp(-1.5, 1.5) * (0.5 + _r.nextDouble() * 0.5) + (_r.nextDouble() - 0.5) * 0.6;
    _hr = _hr.clamp(55, 130);

    // SpO₂ y temperatura: deriva muy lenta.
    _spo2 = (_spo2 + (_r.nextDouble() - 0.5) * 0.04).clamp(96.2, 98.8);
    _temp = (_temp + (_r.nextDouble() - 0.5) * 0.004 + (walking ? 0.0008 : -0.0006)).clamp(36.3, 36.9);
    _restingHr = (_restingHr + (_r.nextDouble() - 0.5) * 0.02).clamp(64, 76);

    return steps;
  }
}
