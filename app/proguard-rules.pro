# Keep Room entities, DAOs, and backup DTOs safe under R8
-keep class com.madni.labourrecord.data.local.** { *; }
-keep class com.madni.labourrecord.domain.backup.** { *; }
-keep class com.madni.labourrecord.domain.model.** { *; }

# Gson serialization rules
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Preserve line numbers for crash debugging
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
