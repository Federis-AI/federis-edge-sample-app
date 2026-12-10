# LiteRT-LM callbacks/JNI and Gson/Kotlin reflection depend on vendor names.
# Previously supplied as a consumer rule by com.federis.edge:litert; the app now owns the engine adapter.
-keep class com.google.ai.edge.litertlm.** { *; }
