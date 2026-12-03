# NxD4S Android

Offline Android app for the NxD4S lesion-delineation pipeline: take a photo, see every
step of the pipeline, and get the final lesion mask. Everything runs on the device.

Research demo only. It is not a medical device and does not diagnose skin disease.

## Build

```
./gradlew assembleDebug
```

Requires JDK 17+ and an Android SDK with platform 36 (`ANDROID_HOME`).
