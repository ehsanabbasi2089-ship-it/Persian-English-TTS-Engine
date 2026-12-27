"""Unified Persian/English synthesis using Piper voice models."""
import shutil
import subprocess
import tempfile
import wave
from pathlib import Path

from .language_router import split_mixed_text
from .normalizer import normalize_english, normalize_persian


class TTSConfigError(RuntimeError):
    """Raised when Piper or a voice model is unavailable."""


class PiperUnifiedEngine:
    """Routes mixed text to Persian/English Piper models and joins WAV output."""

    def __init__(self, fa_model: str | Path, en_model: str | Path,
                 piper_executable: str = "piper") -> None:
        self.models = {"fa": Path(fa_model), "en": Path(en_model)}
        self.piper = shutil.which(piper_executable) or (
            piper_executable if Path(piper_executable).is_file() else None
        )
        if not self.piper:
            raise TTSConfigError("Piper executable not found. Install Piper and check PATH.")
        for language, model in self.models.items():
            if not model.is_file():
                raise TTSConfigError(f"Missing {language} voice model: {model}")
            if not Path(str(model) + ".json").is_file():
                raise TTSConfigError(f"Missing model config: {model}.json")

    def synthesize(self, text: str, output: str | Path, fallback: str = "fa") -> Path:
        if not text.strip():
            raise ValueError("text must not be empty")
        if fallback not in self.models:
            raise ValueError("fallback must be 'fa' or 'en'")
        runs = split_mixed_text(text, fallback)
        destination = Path(output)
        destination.parent.mkdir(parents=True, exist_ok=True)

        with tempfile.TemporaryDirectory(prefix="petts-") as temp_dir:
            parts = []
            for index, run in enumerate(runs):
                cleaned = normalize_persian(run.text) if run.language == "fa" else normalize_english(run.text)
                if not cleaned.strip():
                    continue
                part = Path(temp_dir) / f"part-{index}.wav"
                result = subprocess.run(
                    [str(self.piper), "--model", str(self.models[run.language]),
                     "--output_file", str(part)],
                    input=cleaned, text=True, capture_output=True, check=False,
                )
                if result.returncode or not part.is_file() or part.stat().st_size == 0:
                    raise TTSConfigError(
                        result.stderr.strip() or f"Piper failed for {run.language} text"
                    )
                parts.append(part)
            if not parts:
                raise ValueError("No speakable text was found")
            self._join_wav(parts, destination)
        return destination

    @staticmethod
    def _join_wav(parts: list[Path], destination: Path) -> None:
        with wave.open(str(parts[0]), "rb") as first:
            params = first.getparams()
            frames = [first.readframes(first.getnframes())]
        for part in parts[1:]:
            with wave.open(str(part), "rb") as source:
                if source.getparams()[:4] != params[:4]:
                    raise TTSConfigError(
                        "The Persian and English Piper models must output matching WAV "
                        "formats (channels, sample width, frame rate, and compression)."
                    )
                frames.append(source.readframes(source.getnframes()))
        with wave.open(str(destination), "wb") as target:
            target.setparams(params)
            for chunk in frames:
                target.writeframes(chunk)
