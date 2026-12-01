# Reglas de R8 para el build de release de SuenaPago.

# Componentes declarados en el manifiesto (servicios, receivers, workers) los conserva AAPT;
# los Worker se crean por reflexión con su constructor (Context, WorkerParameters).
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Escáner QR (zxing-android-embedded) usa su CaptureActivity por nombre.
-keep class com.journeyapps.barcodescanner.** { *; }

# OkHttp / Okio: avisos de clases opcionales que no existen en Android.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Mantener nombres de enums guardados en SharedPreferences (Mode, SpeechTemplate, NameMode).
-keepclassmembers enum pe.suenapago.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    **[] $VALUES;
    public *;
}
-keepnames enum pe.suenapago.** { *; }
