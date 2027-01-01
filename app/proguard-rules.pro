# SLORA release rules. Room, OkHttp and Compose ship their own consumer rules.
-keep class com.slora.ai.automation.PhoneControlService { *; }
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
