# Build

JDK 17 or newer and the Android SDK (platform 36). Set `sdk.dir` in `local.properties`.

```
python tools/get_models.py
gradlew testReleaseUnitTest assembleRelease
```

- The APK is in `app/build/outputs/apk/release` (about 11 MB; the app downloads the model itself, `ModelFile.kt`).
- `get_models.py` also fetches the model into `app/models`, for the tests only.
- The engine tests run on Windows and need the files from `sherpa-onnx-v1.13.8-win-x64-jni.tar.bz2`
  (sherpa-onnx releases) in `tools/win-jni`.
- Without `SV_KS_FILE`, `SV_KS_PASS` and `SV_KEY_PASS` the APK is signed with the debug key: for trials only.
- Icon: `python tools/make_icon.py NotoSansTC-Bold.otf`
