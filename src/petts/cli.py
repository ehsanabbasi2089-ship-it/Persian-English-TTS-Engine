"""Command-line interface for unified Persian-English eSpeak TTS."""
import argparse
from pathlib import Path
from .espeak_engine import ESpeakUnifiedEngine


def main() -> None:
    parser = argparse.ArgumentParser(description="One-profile Persian-English TTS")
    parser.add_argument("--text", required=True, help="Persian and/or English text")
    parser.add_argument("--output", default="speech.wav")
    parser.add_argument("--fallback", choices=("fa", "en"), default="fa")
    parser.add_argument("--variant", default="", help="Optional shared eSpeak voice variant")
    args = parser.parse_args()
    engine = ESpeakUnifiedEngine(variant=args.variant)
    output = engine.synthesize(args.text, Path(args.output), fallback=args.fallback)
    print(f"Audio saved: {output}")


if __name__ == "__main__":
    main()
