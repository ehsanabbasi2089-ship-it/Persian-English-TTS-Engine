# Persian-English TTS Engine

A Persian/English text-to-speech core using Piper for local neural voice synthesis.

## Current scope

- Persian (fa) and English (en) voice selection.
- Conservative Persian normalization for common Arabic/Persian letter variants.
- Piper command-line integration with model/config validation.
- WAV output and automated text-normalization tests.

Voice model files are not included. A working installation needs two compatible Piper ONNX voice models and their matching ONNX JSON configuration files. Pronunciation quality depends on the selected models; text normalization alone cannot guarantee perfect pronunciation.

## Install

Python 3.10+ is required.

    python -m pip install -e ".[piper,dev]"
    pytest

## Run

    petts --language fa --text "سلام، حال شما چطور است؟" --fa-model models/fa.onnx --en-model models/en.onnx --output output/fa.wav

    petts --language en --text "Hello, how are you?" --fa-model models/fa.onnx --en-model models/en.onnx --output output/en.wav

Each model must have its matching config beside it, for example fa.onnx.json.

## Architecture

- src/petts/normalizer.py: language-specific text cleanup.
- src/petts/engine.py: validates assets and invokes Piper without shell interpolation.
- src/petts/cli.py: command-line interface.
- tests/: tests that do not require downloaded voice models.

## Android roadmap

This repository is the reusable synthesis core, not an Android APK yet. The next stage is to package a compatible inference runtime for Android, add model management and an accessible Android interface, then build and test an APK on Android CI. Desktop Piper binaries cannot simply be bundled into an Android app.

## Licensing

This project's code is MIT licensed. Piper and voice models have separate licenses; check each model's license before redistribution.
