# MOSS Android integration — engineering status

This branch starts the native MOSS-TTS-Nano migration without removing the existing Piper engine prematurely.

## Added
- ONNX Runtime Android dependency (`1.20.0`).
- Pure-Java SentencePiece dependency (`sentencepiece4j:1.0.2`).
- `MossTextTokenizer`, an adapter for loading `tokenizer.model` from app-private storage and encoding text to token IDs.

## Remaining work
1. Validate token IDs against the official MOSS tokenizer for Persian, English, and mixed-script text.
2. Port and adapt the ONNX prefill/decode/audio-codec pipeline.
3. Add resumable, integrity-checked model downloads and storage checks.
4. Connect synthesis to Android `TextToSpeechService` callbacks.
5. Verify one shared speaker identity across Persian and English.
6. Build and run audio tests, then test TalkBack on a physical phone.

The upstream Android sample is a pre-tokenized smoke test, not a production TTS service. The current TTS service still uses Piper. This branch is not yet a MOSS-powered replacement APK.
