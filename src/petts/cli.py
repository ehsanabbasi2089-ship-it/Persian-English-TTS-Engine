"""Command-line interface."""
import argparse
from pathlib import Path
from .engine import PiperEngine
from .normalizer import normalize_text


def main() -> None:
    parser = argparse.ArgumentParser(description="Persian-English Piper TTS")
    parser.add_argument("--language", choices=("fa", "en"), required=True)
    parser.add_argument("--text", required=True)
    parser.add_argument("--fa-model", required=True)
    parser.add_argument("--en-model", required=True)
    parser.add_argument("--output", default="speech.wav")
    args = parser.parse_args()
    engine = PiperEngine(args.fa_model, args.en_model)
    text = normalize_text(args.text, args.language)
    print(f"Audio saved: {engine.synthesize(text, args.language, Path(args.output))}")


if __name__ == "__main__":
    main()
