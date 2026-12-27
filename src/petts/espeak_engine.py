"""Single-profile Persian/English synthesis using eSpeak NG."""
import shutil
import subprocess
import tempfile
import wave
from pathlib import Path

from .language_router import split_mixed_text
from .normalizer import normalize_english, normalize_persian

class ESpeakConfigError(RuntimeError):
    """Raised when eSpeak NG is unavailable or output is invalid."""

class ESpeakUnifiedEngine:
    def __init__(self, executable: str = "espeak-ng", variant: str = "") -> None:
        self.executable = shutil.which(executable) or (executable if Path(executable).is_file() else None)
        if not self.executable:
            raise ESpeakConfigError("eSpeak NG executable not found.")
        if variant and not variant.replace("_", "").isalnum():
            raise ValueError("variant must contain only letters, digits, or underscores")
        self.variant = variant

    def _voice(self, language: str) -> str:
        return f"{language}+{self.variant}" if self.variant else language

    def synthesize(self, text: str, output: str | Path, fallback: str = "fa") -> Path:
        if not text.strip():
            raise ValueError("text must not be empty")
        if fallback not in {"fa", "en"}:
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
                    [str(self.executable), "-v", self._voice(run.language), "-w", str(part), cleaned],
                    capture_output=True, text=True, check=False,
                )
                if result.returncode or not part.is_file():
                    raise ESpeakConfigError(result.stderr.strip() or f"eSpeak NG failed for {run.language}")
                parts.append(part)
            if not parts:
                raise ValueError("No speakable text was found")
            self._join_wav(parts, destination)
        return destination

    @staticmethod
    def _join_wav(parts: list[Path], destination: Path) -> None:
        with wave.open(str(parts[0]), "rb") as first:
            params = first.getparams()
            chunks = [first.readframes(first.getnframes())]
        for part in parts[1:]:
            with wave.open(str(part), "rb") as source:
                if source.getparams()[:4] != params[:4]:
                    raise ESpeakConfigError("eSpeak produced incompatible WAV formats")
                chunks.append(source.readframes(source.getnframes()))
        with wave.open(str(destination), "wb") as target:
            target.setparams(params)
            for chunk in chunks:
                target.writeframes(chunk)
