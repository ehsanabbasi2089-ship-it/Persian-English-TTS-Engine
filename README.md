# Persian-English Unified Piper TTS

A Persian-English text-to-speech project built around **Piper**, designed to use one consistent bilingual speaker identity for both languages. The Android app uses one bilingual acoustic model trained on Persian and English recordings from the Reza Hedayatfar and Ibrahim Walk datasets.

## How it works

- Piper is the speech synthesis engine; eSpeak NG is not the primary engine.
- Persian and English segments are detected automatically, including mixed-language sentences.
- The Android app uses the single **Reza And Ibrahim FA/EN** bilingual Piper model, trained on both Persian and English data.
- The resulting WAV segments are joined into one output file.
- The caller can choose the fallback language for digits, punctuation, and other characters that do not identify a script.

**One-voice design:** the Android app packages one bilingual acoustic model and exposes one selectable voice identity for Persian and English. It phonemizes each script with the matching language rules before passing it to the same model.

## Requirements

- Python 3.10+
- Piper executable available on PATH
- The bilingual Reza And Ibrahim Piper ONNX model and its matching JSON config.

Install the project:

    python -m pip install -e ".[dev]"
    pytest

Both Piper models must produce WAV files with matching channel count, sample width, sample rate, and compression settings so the segments can be joined safely.

## Run

    petts --text "سلام! Hello, how are you؟" --fa-model models/persian.onnx --en-model models/english.onnx --output speech.wav

Or from Python:

    from petts.engine import PiperUnifiedEngine

    engine = PiperUnifiedEngine(
        fa_model="models/persian.onnx",
        en_model="models/english.onnx",
    )
    engine.synthesize("سلام! Hello, how are you؟", "speech.wav")

## Android system Text-to-Speech integration

The Android release must install as a **system Text-to-Speech engine**, so it appears in Android's Text-to-Speech output / Preferred engine list and can be selected for TalkBack and other apps.

This requires a real Android application containing:

- An Android TextToSpeechService registered in AndroidManifest.xml with the TTS service intent and metadata.
- A Piper-compatible Android native runtime (JNI / ONNX Runtime); the desktop Piper command-line executable is not usable inside Android.
- Persian and English Piper voice models, plus automatic language-run detection for mixed text.
- Streaming audio callbacks, stop handling, speech-rate and pitch handling, and accessible voice/settings screens.
- Device testing with TalkBack before calling the APK ready.

The Python package remains a prototype for language routing and WAV synthesis. The native Android module now registers a real system Text-to-Speech service; the APK still requires on-device speech and TalkBack testing before it can be called release-ready.

## Licensing

Check Piper's license, each voice model's license, and attribution requirements before redistributing models or an Android build. Project code and voice models may have different licenses.


## Android system TTS app

An Android app module is provided in `android-app/`. It registers a real Android `TextToSpeechService`, exposes one shared bilingual voice identity, bundles the single Persian-English Piper model and its phoneme metadata in the APK, and routes mixed Persian/Latin text by script. It uses sherpa-onnx for on-device ONNX inference and Piper phonemization.

### Build

Use Android Studio with JDK 17, Android SDK 35, and Gradle 8.7 or newer. Open the `android-app` directory as the project, or run:

```bash
gradle -p android-app :app:assembleDebug
```

The debug APK is written to `android-app/app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds this APK and uploads it as an artifact when the Android module changes.

### Install and select

1. Install the APK.
2. Open it once; the bundled voice model and its metadata are copied into app-private storage automatically. This first preparation does not require internet access.
3. Open Android Text-to-Speech settings and select **موتور گفتار فارسی و انگلیسی** as the preferred engine.
4. In TalkBack, choose the system preferred TTS engine and test both languages.

The first Android implementation is an integration baseline. It still needs a successful device/build test and listening checks for pronunciation, mixed-script punctuation, stop behavior, and speed on the target phone before it should be considered release-ready.


### Single bilingual voice

The Android app uses the single **Reza And Ibrahim FA/EN** bilingual model, trained on Persian and English recordings. The model card describes it as a Persian/English VITS model and credits both datasets. Source: [Reza And Ibrahim model card](https://huggingface.co/mah92/Reza-And-Ibrahim-FA_EN-Piper-TTS-Model).
