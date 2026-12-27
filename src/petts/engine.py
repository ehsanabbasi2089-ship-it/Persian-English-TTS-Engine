"""Piper command-line adapter."""
import shutil
import subprocess
from pathlib import Path


class TTSConfigError(RuntimeError):
    """Raised when Piper or a voice model is unavailable."""


class PiperEngine:
    def __init__(self, fa_model: str | Path, en_model: str | Path,
                 piper_executable: str = "piper") -> None:
        self.models = {"fa": Path(fa_model), "en": Path(en_model)}
        self.piper = shutil.which(piper_executable) or (
            piper_executable if Path(piper_executable).is_file() else None
        )
        if not self.piper:
            raise TTSConfigError("Piper executable not found. Install piper-tts and check PATH.")
        for language, model in self.models.items():
            if not model.is_file():
                raise TTSConfigError(f"Missing {language} voice model: {model}")
            if not Path(str(model) + ".json").is_file():
                raise TTSConfigError(f"Missing model config: {model}.json")

    def synthesize(self, text: str, language: str, output: str | Path) -> Path:
        if language not in self.models:
            raise ValueError("language must be 'fa' or 'en'")
        if not text.strip():
            raise ValueError("text must not be empty")
        destination = Path(output)
        destination.parent.mkdir(parents=True, exist_ok=True)
        result = subprocess.run(
            [str(self.piper), "--model", str(self.models[language]),
             "--output_file", str(destination)],
            input=text, text=True, capture_output=True, check=False
        )
        if result.returncode:
            destination.unlink(missing_ok=True)
            raise RuntimeError(f"Piper failed ({result.returncode}): {result.stderr.strip()}")
        if not destination.is_file() or destination.stat().st_size == 0:
            raise RuntimeError("Piper completed but produced no audio file")
        return destination
