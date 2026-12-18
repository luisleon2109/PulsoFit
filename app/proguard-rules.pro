# youtubedl-android / yt-dlp (usa reflexión y Jackson para parsear JSON)
-keep class com.yausername.** { *; }
-keepclassmembers class com.yausername.** { *; }
-dontwarn com.yausername.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn java.beans.**
-dontwarn javax.lang.model.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
