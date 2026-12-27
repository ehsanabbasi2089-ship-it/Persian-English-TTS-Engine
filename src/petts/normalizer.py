"""Conservative text cleanup for Persian and English TTS."""
import re
import unicodedata

_ARABIC_TO_PERSIAN = str.maketrans({"ي": "ی", "ى": "ی", "ك": "ک", "ۀ": "هٔ", "ة": "ه"})


def normalize_persian(text: str) -> str:
    text = unicodedata.normalize("NFC", text).translate(_ARABIC_TO_PERSIAN)
    text = text.replace("\u0640", "")
    text = re.sub(r"[\u064B-\u065F\u0670]", "", text)
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\s*\n\s*", "، ", text)
    text = re.sub(r"\s+([،؛.!؟:])", r"\1", text)
    return text.strip()


def normalize_english(text: str) -> str:
    text = unicodedata.normalize("NFC", text)
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\s*\n\s*", ". ", text)
    return text.strip()


def normalize_text(text: str, language: str) -> str:
    if language == "fa":
        return normalize_persian(text)
    if language == "en":
        return normalize_english(text)
    raise ValueError("language must be 'fa' or 'en'")
