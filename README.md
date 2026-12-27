# Persian-English Unified TTS Engine

A compact Persian/English text-to-speech project inspired by eSpeak NG's multilingual workflow.

## Main goal

One selectable voice profile reads Persian and English in the same passage. The engine detects Persian and Latin script runs, applies the correct language pronunciation rules, and joins the resulting audio into one WAV file. The same eSpeak voice-variant setting is applied to both languages.

**Important voice limitation:** eSpeak NG uses formant synthesis. Applying the same variant to Persian and English gives one consistent voice-profile setting, but does not guarantee perfectly identical speaker identity or natural human-like speech across both languages.

## Current implementation

- Persian/English mixed-script detection.
- Automatic splitting and language routing.
- One shared voice-variant setting for both language runs.
- WAV synthesis and joining.
- Persian character normalization.
- Unit tests for language routing and normalization.

## Install

Install eSpeak NG on the host system, then:

    python -m pip install -e ".[dev]"
    pytest

The executable must be available as `espeak-ng` on PATH.

## Run from Python

    from petts.espeak_engine import ESpeakUnifiedEngine

    engine = ESpeakUnifiedEngine(variant="m3")
    engine.synthesize("سلام! Hello, how are you؟", "output.wav", fallback="fa")

The variant is optional and shared across both languages. The fallback controls text containing only digits or punctuation.

## Architecture

- `src/petts/language_router.py`: detects and splits Persian/English runs.
- `src/petts/espeak_engine.py`: applies one voice profile and produces a continuous WAV.
- `src/petts/normalizer.py`: conservative text cleanup.
- `tests/`: automated tests.

## Android roadmap

This is not an APK yet. The Android stage must compile or package the eSpeak NG native library for Android, connect it to Android's TextToSpeech service interface, and test mixed-language reading with TalkBack. Desktop executables cannot be copied directly into an Android APK.

## Licensing

Check eSpeak NG's license and attribution requirements before distributing a bundled Android build. Project code and dependencies may have separate licenses.
