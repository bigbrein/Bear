# Readable crash reports.
-keepattributes SourceFile,LineNumberTable

# youtubedl-android and the libraries it uses to unpack Python/FFmpeg and read update
# information rely on reflection, so keep them whole. The savings are elsewhere.
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-keep class org.apache.commons.io.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Optional desktop-Java features that don't exist on Android and are never used.
-dontwarn java.beans.**
-dontwarn org.tukaani.xz.**
-dontwarn org.w3c.dom.bootstrap.**
