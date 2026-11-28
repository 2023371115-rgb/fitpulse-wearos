# FitPulse Wear OS

Aplicacion Flutter para wearable/reloj inteligente.

## Incluye

- Pantalla de configuracion de PIN.
- Login/desbloqueo por PIN.
- Biometria opcional con `local_auth`.
- Dashboard protegido.
- Cierre de sesion.
- Modo demo sin conexion.
- Lectura opcional de metricas desde backend usando JWT.

## Requisitos

- Flutter SDK
- Emulador Wear OS o dispositivo Android compatible

## Instalacion

```bash
flutter pub get
```

## Ejecutar en Wear OS

Lista dispositivos:

```bash
flutter devices
```

Ejecuta en el emulador Wear OS:

```bash
flutter run -d emulator-5554
```

## Ejecutar con token real

Si tienes JWT generado por el backend/web:

```bash
flutter run -d emulator-5554 --dart-define=FITPULSE_TOKEN=tu_jwt
```

En emulador Android, el backend local de la PC se consume como:

```text
http://10.0.2.2:3000
```

## Sensores del reloj

La app lee los sensores reales del reloj por el canal `fitpulse/sensors`
(`android/app/src/main/kotlin/.../SensorBridge.kt`):

- Ritmo cardíaco (`TYPE_HEART_RATE`, permiso `BODY_SENSORS`).
- Podómetro (`TYPE_STEP_COUNTER`, permiso `ACTIVITY_RECOGNITION`): se envían
  solo los pasos nuevos desde la lectura anterior.
- Acelerómetro: intensidad de movimiento.
- Batería real del reloj.

La app pide los permisos al abrir el dashboard. Si el reloj no tiene un sensor o
no se concedió el permiso, ese valor se simula y la pantalla muestra
"Simulado" en lugar de "Sensores reales".

En el emulador Wear OS revisa en **Extended controls → Virtual sensors** qué
sensores simula tu imagen del emulador; en un reloj físico se usan los sensores
del reloj.

## Servidor

Por defecto la app usa la API en AWS (`http://34.228.70.230`). Para otra
dirección:

```bash
flutter run -d emulator-5554 --dart-define=FITPULSE_API_URL=http://10.0.2.2:3000
```

## Pruebas de seguridad

- Intentar entrar sin PIN configurado.
- Crear PIN local.
- Cerrar sesion y verificar que vuelve al login.
- Probar PIN incorrecto y bloqueo por intentos.
- Revisar que el PIN se guarda como hash/salt mediante almacenamiento seguro.

## Entrega academica

Este repo cubre la practica de smartwatch: autenticacion por PIN, biometria
opcional, pantalla protegida, cierre de sesion y pruebas de seguridad en Wear OS.
