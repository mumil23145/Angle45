# Angle45

**Angle45** is an Android prototype for helping a user aim a phone camera at a selected point on a building and receive an alert when the line of sight reaches an elevation angle of **45° above the local horizontal**.

## First-version workflow

1. Open the rear camera preview.
2. Aim the center reticle at the chosen point on the building's top edge.
3. Keep the phone level side-to-side (roll near 0°).
4. View the estimated elevation angle live.
5. Receive a vibration and sound alert when the angle is within a configurable tolerance of 45°.

## Technical approach

- Kotlin and Android.
- CameraX for the camera preview.
- Android rotation-vector / accelerometer / gyroscope sensor data for device orientation.
- Camera intrinsics and camera-to-device coordinate calibration to convert the reticle's image location into a world-direction ray.
- All processing is intended to run on-device. No account, location, network, or image-upload permission is needed for the core measurement.

**Important:** Device pitch alone is not the target angle. The app must calculate the direction of the camera ray through the reticle relative to gravity/local horizontal. Sensor fusion and camera-axis calibration are required.

## Development status

This repository currently contains the project definition and development plan. The Android implementation and measurement validation are not yet complete.

See [docs/DEVELOPMENT_PLAN.md](docs/DEVELOPMENT_PLAN.md) for milestones and acceptance checks.

## Privacy

The initial prototype should request only camera permission when the camera is in use. Motion sensors are accessed through Android sensor APIs and do not require a runtime permission. No images or sensor readings should leave the device.
