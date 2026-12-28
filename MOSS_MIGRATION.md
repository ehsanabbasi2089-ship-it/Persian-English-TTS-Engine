# آواخوان — مهاجرت به MOSS-TTS-Nano

## نقطهٔ ذخیره‌شده
- شاخهٔ کاری: `moss-nano-migration`
- کد قبلی Piper در این شاخه حذف شده است؛ دو فایل `PiperRuntime.kt` و `PiperModelManager.kt` دیگر وجود ندارند.
- وابستگی‌های Sherpa-ONNX و Piper Phonemize از اپ حذف شده‌اند تا کتابخانهٔ native تکراری ONNX Runtime ایجاد نشود.
- شاخهٔ `main` دست‌نخورده باقی مانده تا نسخهٔ قبلی به‌عنوان نقطهٔ بازگشت محفوظ باشد. پس از تأیید کامل MOSS می‌توان تغییرات را جایگزین نسخهٔ اصلی کرد.
- آخرین نقطهٔ ذخیره‌شدهٔ پیش از حذف Piper در تاریخ 2026-12-28 در تاریخچهٔ همین شاخه موجود است.

## کارهای انجام‌شده در مهاجرت
1. کد نمونهٔ Android ONNX مربوط به MOSS-TTS-Nano به پروژه منتقل شده است.
2. خروجی PCM تک‌کاناله به موتور اضافه شده است.
3. سرویس Android TTS از فراخوانی Piper به `MossRuntime` تغییر داده شده است.
4. پل Kotlin/JNI برای SentencePiece اضافه شده است؛ پیاده‌سازی native با CMake و SentencePiece ساخته می‌شود.
5. وابستگی‌های Piper و Sherpa از Gradle حذف شده‌اند.
6. گردش‌کار GitHub Actions برای دریافت مدل‌ها و ساخت APK آفلاین بازنویسی شده است.
7. بررسی کامپایل Kotlin نسخهٔ پایهٔ MOSS پیش‌تر موفق بوده؛ این نتیجه، موفقیت ساخت native یا APK نهایی را تأیید نمی‌کند.

## وضعیت فعلی و کارهای باز
- دریافت مدل‌های ONNX و codec از مخازن رسمی در زمان CI تنظیم شده است؛ هنوز خروجی واقعی APK با این فایل‌ها تأیید نشده.
- SentencePiece JNI تازه اضافه شده و باید در CI کامپایل و با tokenizer.model واقعی آزمایش شود.
- باید مسیرهای فایل‌های manifest و وزن‌های external-data در بستهٔ مدل با کد Android تطبیق داده شوند.
- باید سرویس TTS با متن فارسی، انگلیسی و ترکیبی آزمایش شود؛ در حال حاضر تولید صدا در سطح جمله انجام می‌شود، نه استریم واقعی فریم‌به‌فریم.
- لغو درخواست در زمان اجرای inference هنوز نمی‌تواند اجرای ONNX را در میانهٔ همان فراخوانی متوقف کند؛ لغو بین بخش‌های متن بررسی می‌شود.
- نرخ گفتار و pitch هنوز به موتور MOSS نگاشت نشده‌اند.
- اندازهٔ APK و حجم نصب‌شده باید پس از دریافت واقعی همهٔ فایل‌ها اندازه‌گیری شوند.
- پس از ساخت APK، تست نصب و اجرای آفلاین، TalkBack، متن طولانی، توقف، حافظه، گرما و کیفیت صدای هر دو زبان ضروری است.

## الزامات قطعی
- پس از نصب، تولید صدا باید بدون اینترنت کار کند.
- یک هویت صوتی واحد برای فارسی و انگلیسی حفظ شود.
- هیچ فشرده‌سازی مخرب یا کاهش کیفیت بدون تست شنیداری انجام نشود.
- برنامه باید به‌عنوان Android TextToSpeechService قابل انتخاب باشد و با TalkBack کار کند.
- تا زمانی که APK ساخته و روی گوشی واقعی آزمایش نشده، آن را نسخهٔ نهایی یا بدون ایراد معرفی نکن.

## ساخت
Workflow: `.github/workflows/android-apk.yml`
Artifact مورد انتظار پس از موفقیت workflow: `Avakhan-MOSS-debug.apk`
شاخهٔ کاری: https://github.com/ehsanabbasi2089-ship-it/Persian-English-TTS-Engine/tree/moss-nano-migration

## منابع رسمی
- MOSS-TTS-Nano: https://github.com/OpenMOSS/MOSS-TTS-Nano
- نمونهٔ Android ONNX و راهنمای توکن‌سازی: https://github.com/OpenMOSS/MOSS-TTS-Nano/tree/main/examples/android_onnx_runtime
- مدل ONNX: https://huggingface.co/OpenMOSS-Team/MOSS-TTS-Nano-100M-ONNX
- Audio Tokenizer ONNX: https://huggingface.co/OpenMOSS-Team/MOSS-Audio-Tokenizer-Nano-ONNX
- SentencePiece: https://github.com/google/sentencepiece
