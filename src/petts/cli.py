"""Command-line interface for unified Persian/English Piper TTS."""
import argparse
from pathlib import Path

from .engine import PiperUnifiedEngine


def main() -> None:
    parser = argparse.ArgumentParser(description="Automatic Persian/English Piper TTS")
    parser.add_argument("--text", required=True, help="Persian and/or English text")
    parser.add_argument("--output", default="speech.wav")
    parser.add_argument("--fa-model", required=True, help="Path to Persian Piper ONNX model")
    parser.add_argument("--en-model", required=True, help="Path to English Piper ONNX model")
    parser.add_argument("--fallback", choices=("fa", "en"), default="fa")
    args = parser.parse_args()
    engine = PiperUnifiedEngine(args.fa_model, args.en_model)
    output = engine.synthesize(args.text, Path(args.output), fallback=args.fallback)
    print(f"Audio saved: {output}")


if __name__ == "__main__":
    main()
