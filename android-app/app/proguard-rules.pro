# ONNX Runtime uses JNI/reflection; preserve its public runtime classes.
-keep class ai.onnxruntime.** { *; }

# Android-instantiated components and the class whose native method is resolved by JNI.
-keep class com.ehsanabbasi.persianenglishtts.MainActivity { *; }
-keep class com.ehsanabbasi.persianenglishtts.PersianEnglishTtsService { *; }
-keep class com.ehsanabbasi.persianenglishtts.MossSentencePieceTokenizer { *; }
