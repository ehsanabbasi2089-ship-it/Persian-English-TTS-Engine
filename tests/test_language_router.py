from petts.language_router import split_mixed_text

def test_detects_mixed_script_runs():
    runs = split_mixed_text("سلام Hello دنیا")
    assert [(r.language, r.text) for r in runs] == [
        ("fa", "سلام "), ("en", "Hello "), ("fa", "دنیا")
    ]

def test_digits_use_fallback_language():
    assert split_mixed_text("123", "en")[0].language == "en"
