"""Detect and split Persian/English mixed text into language runs."""
import re
from dataclasses import dataclass

_PERSIAN = re.compile(r"[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF]")
_LATIN = re.compile(r"[A-Za-z]")

@dataclass(frozen=True)
class TextRun:
    language: str
    text: str

def split_mixed_text(text: str, fallback: str = "fa") -> list[TextRun]:
    if fallback not in {"fa", "en"}:
        raise ValueError("fallback must be 'fa' or 'en'")
    runs: list[TextRun] = []
    current_lang, current = fallback, ""
    for char in text:
        if _PERSIAN.match(char):
            lang = "fa"
        elif _LATIN.match(char):
            lang = "en"
        else:
            lang = current_lang
        if current and lang != current_lang:
            runs.append(TextRun(current_lang, current))
            current = ""
        current_lang = lang
        current += char
    if current:
        runs.append(TextRun(current_lang, current))
    merged: list[TextRun] = []
    for run in runs:
        if merged and merged[-1].language == run.language:
            prev = merged.pop()
            merged.append(TextRun(run.language, prev.text + run.text))
        else:
            merged.append(run)
    return merged
