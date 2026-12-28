# MOSS Android integration — engineering status

## Connected in this branch
- Android TextToSpeechService now calls the MOSS runtime instead of Piper.
- One built-in MOSS reference speaker is used for Persian and English requests.
- Official TTS and codec model repositories are discovered through the Hugging Face model-tree API and downloaded into app-private storage on first setup.
- Downloads are size-checked against the repository metadata and written through temporary files before being promoted.
- SentencePiece tokenization feeds the ONNX prefill/decode/audio-codec pipeline.
- Synthesized WAV audio is converted to mono PCM chunks for Android TTS callbacks.
- Piper and sherpa-onnx dependencies have been removed to avoid shipping two competing engines.

## Still requires device validation
- Confirm SentencePiece4J token IDs match the official Python tokenizer for Persian, English, and mixed text.
- Confirm all ONNX external-data files are discovered and downloaded by the model-tree API on device.
- Measure first-download storage and runtime memory on a physical Android device.
- Listen to Persian and English samples and check speaker consistency, pronunciation, and latency.
- Verify TalkBack can select and use the service reliably.

This is an integration build, not yet a device-validated release. The model weights are downloaded after installation and are not bundled into the APK.
