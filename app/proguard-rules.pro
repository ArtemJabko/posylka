# ------------------------------------------------------------------------------
# Posylka («Посилка») R8 / ProGuard rules
# ------------------------------------------------------------------------------

# Keep annotations, inner classes, and generic signatures needed by serialization, Room & Glance
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# ------------------------------------------------------------------------------
# kotlinx.serialization (all @Serializable DTOs, enums, Companion & $serializer)
# ------------------------------------------------------------------------------
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ua.rienquunreve.posylka.**$$serializer { *; }
-keep,includedescriptorclasses class ua.rienquunreve.posylka.**$serializer { *; }
-keepclassmembers class ua.rienquunreve.posylka.** {
    *** Companion;
}
-keepclasseswithmembers class ua.rienquunreve.posylka.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class ua.rienquunreve.posylka.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class ua.rienquunreve.posylka.** { *; }
-keep @kotlinx.serialization.Serializable interface ua.rienquunreve.posylka.** { *; }

# ------------------------------------------------------------------------------
# Room database, entities, DAOs & KSP-generated *_Impl classes
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class ua.rienquunreve.posylka.** { *; }
-keep @androidx.room.Dao interface ua.rienquunreve.posylka.** { *; }
-keep class ua.rienquunreve.posylka.data.db.**_Impl { *; }
-keep class ua.rienquunreve.posylka.data.db.**_Impl$* { *; }
-dontwarn androidx.room.paging.**

# ------------------------------------------------------------------------------
# WorkManager workers (instantiated reflectively by WorkManager)
# ------------------------------------------------------------------------------
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class ua.rienquunreve.posylka.** extends androidx.work.ListenableWorker { *; }
-keep class * extends androidx.work.InputMerger {
    public <init>();
}

# ------------------------------------------------------------------------------
# Application, Activities, BroadcastReceivers, FileProvider & Glance Widgets
# ------------------------------------------------------------------------------
-keep class ua.rienquunreve.posylka.PosylkaApp { *; }
-keep class ua.rienquunreve.posylka.MainActivity { *; }
-keep class ua.rienquunreve.posylka.** extends android.app.Activity { *; }
-keep class ua.rienquunreve.posylka.** extends android.content.BroadcastReceiver { *; }
-keep class ua.rienquunreve.posylka.widget.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
-keep class androidx.core.content.FileProvider { *; }

# ------------------------------------------------------------------------------
# Kotlin Coroutines
# ------------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ------------------------------------------------------------------------------
# OkHttp (suppress warnings for optional JVM TLS providers & JSR-305 annotations)
# ------------------------------------------------------------------------------
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
