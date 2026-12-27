# Persian-English Unified Piper TTS

A Persian-English text-to-speech project built around **Piper**, designed to use one consistent bilingual speaker identity for both languages. It automatically detects Persian and English text and routes each segment to the corresponding language model trained for the same speaker, Reza Ibrahim.

## How it works

- Piper is the speech synthesis engine; eSpeak NG is not the primary engine.
- Persian and English segments are detected automatically, including mixed-language sentences.
- Persian and English use the paired **Reza Ibrahim** Piper models, trained from the same speaker/dataset, so the voice identity stays consistent across languages.
- The resulting WAV segments are joined into one output file.
- The caller can choose the fallback language for digits, punctuation, and other characters that do not identify a script.

**One-voice design:** the Persian and English acoustic models are separate files because Piper's published voices are language-specific, but both files are the paired Reza Ibrahim speaker models. The Android app exposes one bilingual voice identity and downloads both language files with one button. This is one selectable voice, not two different speakers.

## Requirements

- Python 3.10+
- Piper executable available on PATH
- The paired Reza Ibrahim Persian and English Piper ONNX models and their matching JSON configs (same speaker identity).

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

The current Python package is a prototype for language routing and WAV synthesis. **It is not yet an Android TTS service or an APK, and it will not appear in Android settings until that Android integration is built and installed.**

## Licensing

Check Piper's license, each voice model's license, and attribution requirements before redistributing models or an Android build. Project code and voice models may have different licenses.


## Android system TTS app

An Android app module is now provided in `android-app/`. It registers a real Android `TextToSpeechService`, exposes Persian (fa-IR) and English (en-US) voices, downloads Piper model packages, and routes mixed Persian/Latin text by script. It uses sherpa-onnx for on-device ONNX inference and Piper phonemization.

### Build

Use Android Studio with JDK 17, Android SDK 35, and Gradle 8.7 or newer. Open the `android-app` directory as the project, or run:

```bash
gradle -p android-app :app:assembleDebug
```

The debug APK is written to `android-app/app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds this APK and uploads it as an artifact when the Android module changes.

### Install and select

1. Install the APK.
2. Open it and download the Persian and English voice models. The downloads are large and require an internet connection; synthesis itself runs locally after download.
3. Open Android Text-to-Speech settings and select **موتور گفتار فارسی و انگلیسی** as the preferred engine.
4. In TalkBack, choose the system preferred TTS engine and test both languages.

The first Android implementation is an integration baseline. It still needs a successful device/build test and listening checks for pronunciation, mixed-script punctuation, stop behavior, and speed on the target phone before it should be considered release-ready.


### Single bilingual voice

The Android app uses the paired **Reza Ibrahim** Persian and English models. The model cards identify the same speaker and dataset for `fa_IR` and `en_US`, with 22,050 Hz audio. The app exposes one bilingual voice identity and a single download action for both model files. Sources: [Persian model card](https://huggingface.co/rhasspy/piper-voices/tree/main/fa/fa_IR/reza_ibrahim/medium), [English model card](https://huggingface.co/rhasspy/piper-voices/tree/main/en/en_US/reza_ibrahim/medium).
