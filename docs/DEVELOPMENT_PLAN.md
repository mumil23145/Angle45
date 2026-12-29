# Angle45 development plan

## Goal

Build an Android app that alerts when the camera's center reticle is aimed at a selected point whose line-of-sight elevation is 45° above the local horizontal.

The user manually aims at the top edge. Automatic building/top detection is explicitly out of scope for the first version.

## Measurement model

1. Obtain the camera preview's active camera characteristics and intrinsic calibration where available.
2. Define the reticle pixel in the preview coordinate system and map it correctly through preview crop, rotation, and scaling into the camera image coordinate system.
3. Convert that pixel to a camera-frame ray using the camera intrinsics.
4. Transform the ray into the device/world frame using the camera-to-device mounting transform and Android rotation-vector orientation.
5. Calculate elevation as the angle between the ray and the local horizontal plane derived from gravity.
6. Calculate side-to-side roll separately for the level indicator.

The target angle is the elevation of the reticle ray, not simply the phone's pitch. The camera optical axis may not align perfectly with the phone's sensor axes, and preview transformations must be handled correctly.

## Milestones

### M0 — Repository and requirements
- [x] Create public repository.
- [x] Document the intended workflow and measurement model.
- [ ] Confirm Android minimum/target SDK and build tooling.

### M1 — Sensor-only diagnostic
- [ ] Create a minimal Kotlin Android app.
- [ ] Read rotation-vector sensor data (with a documented fallback if unavailable).
- [ ] Show orientation values and sensor availability.
- [ ] Add a level/roll indicator.
- [ ] Validate against a known level surface and a repeatable angle reference.

### M2 — Camera preview and reticle
- [ ] Add CameraX preview.
- [ ] Draw a fixed center reticle.
- [ ] Correctly map reticle coordinates through preview rotation/crop.
- [ ] Read camera intrinsics when supported.

### M3 — Combined elevation calculation
- [ ] Transform the reticle ray from camera coordinates into world coordinates.
- [ ] Compute elevation relative to local horizontal.
- [ ] Display live angle with smoothing and sensor-quality indication.
- [ ] Add calibration for camera-to-device alignment.

### M4 — 45° alert
- [ ] Add configurable tolerance and hysteresis to avoid repeated alert flicker.
- [ ] Trigger vibration and optional sound when entering the target band.
- [ ] Provide clear status if calibration or sensor data is unavailable.

### M5 — Field validation
- [ ] Compare readings against a trusted inclinometer/reference setup.
- [ ] Test different phone orientations, camera devices, and lighting.
- [ ] Document accuracy, limitations, and calibration procedure.

## Initial acceptance criteria

- Angle display updates smoothly without claiming accuracy before validation.
- Holding the camera reticle on a fixed target while rotating the phone produces a physically consistent elevation estimate.
- A level phone reports approximately 0° for a reticle aimed at a distant point on the horizon, after calibration.
- The 45° alert fires only when the measured elevation enters the configured tolerance band.
- The app works offline and does not upload camera frames.

## Privacy and permissions

- Request CAMERA only while the camera feature is being used.
- Do not request location, microphone, contacts, storage, accessibility, or background-service permissions for the core feature.
- Keep image frames and sensor data on-device.
