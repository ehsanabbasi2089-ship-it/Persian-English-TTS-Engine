# Avakhan Android TTS

This is the native Android implementation of the Persian/English TTS engine.

## Voice model

- One bilingual Piper VITS model: Reza And Ibrahim.
- Model source: rhasspy/piper-voices, pinned to revision `8fe4400ed5491c9af2717f5814a6b1867b3b2a45`.
- Model file: `fa_en-rezahedayatfar-ibrahimwalk-medium.onnx`.
- The ONNX file is SHA-256 verified before installation.
- Persian segments use the `fa` phonemizer voice; English segments use `en-us`.
- The model card credits RezaHedayatfar, IbrahimWalk, and trainer Ali Mahmoudi; the model card declares CC0.

## Build

GitHub Actions workflow: `.github/workflows/android-apk.yml`.

It builds an installable debug APK for Android using the repository's native Android project. The APK is an installation/test build, not a Play Store release.

## Current limitations

- The model is bundled inside the APK from a pinned upstream source and copied to app-private storage on first launch; synthesis is offline.
- Mixed-script segmentation and native TextToSpeechService integration are implemented in the Android source.
- Hardware testing with TalkBack and Samsung devices is still required before describing this build as production-ready.
