# Avakhan MOSS-TTS-Nano migration

Status: migration branch only; the current main branch is the legacy Piper implementation. The upstream MOSS Android ONNX engine source has now been copied into this branch as a baseline, and ONNX Runtime 1.20.0 has been added to the app dependencies. The baseline is not yet wired to the system TTS service. The MOSS engine now also exposes a `synthesizePcm()` method that returns mono float PCM directly (without an intermediate WAV), ready for the future `SynthesisCallback` bridge.

## Existing Android app
- The project already has a real Android `TextToSpeechService` registered in the manifest.
- `PersianEnglishTtsService.kt` currently calls `PiperRuntime`.
- `PiperRuntime.kt` uses Piper phonemization and Sherpa-ONNX.
- `PiperModelManager.kt` expects a bundled bilingual Piper ONNX model, JSON metadata and token map.
- The current service already has mixed-script routing, callback chunking, stop-generation cancellation, sentence pauses and a single exposed voice identity. Preserve these behaviors during migration.

## Target engine
Use **MOSS-TTS-Nano ONNX**, not the larger MOSS-TTS 1.7B/4B/8B variants.
- Upstream lists Persian (fa) and English (en) among the supported languages.
- Upstream provides an Android ONNX Runtime example and an ONNX CPU inference path.
- The Android example is only a smoke test: it accepts pre-tokenized token IDs, writes WAV, and keeps models outside the APK. It is not an Android TTS service.
- Arbitrary text requires SentencePiece tokenization with the matching `tokenizer.model`. This is a required integration task, not an optional enhancement.
- The production service must convert generated audio to mono PCM and stream bounded chunks through Android `SynthesisCallback`, including stop/cancel and cleanup behavior.

## Non-negotiable requirements
- No network access during synthesis or after first installation.
- Persian and English; mixed-script requests must preserve punctuation and numbers.
- One selectable voice identity across both languages. Confirm the same voice prompt is supported and audibly acceptable in both languages before claiming this.
- Keep the app accessible to TalkBack.
- Do not use lossy quantization or claim unchanged quality without a measured listening comparison.
- Do not call any build release-ready until installed on the target phone and tested offline with TalkBack.

## Model packaging constraint
The official Android sample keeps the model files outside the APK. This project requires a self-contained offline install, so model/tokenizer/runtime packaging must be designed deliberately. A compressed asset archive can reduce download packaging overhead but does not reduce the installed model footprint. Measure actual model and codec sizes before choosing APK assets or a bundled offline model pack. Do not promise a small APK before those measurements.

## Implementation order
1. DONE: Import the upstream Android ONNX engine source into a separate package and add ONNX Runtime 1.20.0. DONE: expose mono PCM output via `synthesizePcm()` for eventual TTS callback streaming. The sample still needs a model pack and an execution test.
2. Obtain matching TTS and audio-tokenizer ONNX artifacts; pin exact revisions and verify checksums/licences.
3. Integrate SentencePiece on Android and verify Persian, English and mixed-script token IDs against the official Python tokenizer.
4. Adapt the ONNX runtime to return PCM chunks rather than only writing a WAV file.
5. Replace Piper runtime/model manager with a MOSS runtime/model manager.
6. Connect the MOSS runtime to the existing Android `TextToSpeechService`, retaining the existing cancellation, language routing and accessible settings.
7. Package all model/tokenizer assets locally; no network download at runtime.
8. Build arm64-v8a APK in CI; install and test airplane-mode operation, TalkBack, long text, interruption, memory, heat and audio quality.
9. Only then publish a release APK.

## Upstream references
- MOSS-TTS-Nano: https://github.com/OpenMOSS/MOSS-TTS-Nano
- Android ONNX sample: https://github.com/OpenMOSS/MOSS-TTS-Nano/tree/main/examples/android_onnx_runtime
- Android sample README: https://github.com/OpenMOSS/MOSS-TTS-Nano/blob/main/examples/android_onnx_runtime/README.md
- Model ONNX files: https://huggingface.co/OpenMOSS-Team/MOSS-TTS-Nano-100M-ONNX
- Audio tokenizer ONNX files: https://huggingface.co/OpenMOSS-Team/MOSS-Audio-Tokenizer-Nano-ONNX


## Build diagnostics (2026-12-28)
- Added `.github/workflows/moss-android-build.yml` to run a Kotlin compile check independently of APK native-library packaging.
- The full APK workflow currently fails at `:app:mergeDebugNativeLibs`: both Sherpa-ONNX and ONNX Runtime 1.20.0 contribute `lib/arm64-v8a/libonnxruntime.so`. Do not mask this with an arbitrary `pickFirst`; remove the legacy Sherpa/Piper runtime only after the MOSS service replacement is ready, or pin a compatible single ONNX native runtime.
- The Android service is still wired to `PiperRuntime`; the migration is not yet usable as a MOSS TTS engine.
- SentencePiece is still missing on Android. The upstream Android sample explicitly leaves custom-text tokenization out of scope and requires an Android-compatible SentencePiece path. The ONNX engine currently accepts token IDs only.
- The model and codec ONNX assets, tokenizer.model, checksum verification, service integration, and offline-device tests are still outstanding.
