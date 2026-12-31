# Release shrinking is enabled (isMinifyEnabled/isShrinkResources).
# Room, Hilt and WorkManager ship their own consumer rules; the rules below
# cover kotlinx.serialization, whose generated serializers are looked up
# reflectively for the backup format (see BackupCodec).

-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.example.myledger.**$$serializer { *; }
-keepclassmembers class com.example.myledger.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.myledger.** {
    kotlinx.serialization.KSerializer serializer(...);
}
