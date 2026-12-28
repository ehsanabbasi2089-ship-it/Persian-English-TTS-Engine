# MOSS Android integration — engineering status

## Implemented in this branch
- Android TextToSpeechService calls the MOSS ONNX runtime.
- Persian and English have separate Android locale entries but resolve to the same built-in MOSS reference-speaker prompt.
- The runtime explicitly selects the first bundled speaker, `Junhao`, rather than passing an unknown speaker name and silently falling back.
- TTS and codec model weights are bundled into the APK; first-run setup copies them to app-private storage without network access.
- Model installation uses temporary files and a completion marker so an interrupted first copy is detected and safely retried.
- Unused encoder and alternate decoder ONNX files and their exclusive external-data file are removed during CI packaging.
- SentencePiece tokenization feeds the ONNX prefill/decode/audio-codec pipeline.
- Synthesized WAV output is validated and deleted even if PCM conversion fails.
- Piper and sherpa-onnx dependencies are not included.

## Still requires device validation
- Confirm SentencePiece4J token IDs match the official Python tokenizer for Persian, English, and mixed text.
- Listen to Persian and English samples and assess pronunciation, speaker consistency, and latency.
- Verify Android accepts the language-specific voice entries while both use the same reference-speaker prompt.
- Measure first-run copy time, free-storage requirements, and runtime memory on a physical Samsung device.
- Verify TalkBack can select and use the service reliably.

A successful CI build and embedded-model check do not replace physical-device audio and TalkBack testing.
