import pytest
from petts.normalizer import normalize_english, normalize_persian, normalize_text


def test_persian_arabic_glyphs_are_normalized():
    assert normalize_persian("كتاب عربي") == "کتاب عربی"


def test_persian_whitespace_is_cleaned():
    assert normalize_persian("سلام   دنیا  ") == "سلام دنیا"


def test_english_whitespace_is_cleaned():
    assert normalize_english("hello   world") == "hello world"


def test_language_must_be_supported():
    with pytest.raises(ValueError):
        normalize_text("hello", "tr")
