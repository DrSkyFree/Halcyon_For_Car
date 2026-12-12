# ProGuard rules for Halcyon

# JNI entry points are resolved by class and method names.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Lyricon is a provider-facing API; keep its published model names stable.
-keep class io.github.proify.lyricon.** { *; }
-dontwarn io.github.proify.lyricon.**

# SuperLyricApi references this hidden framework class on supported systems.
-keep class com.hchen.superlyricapi.** { *; }
-dontwarn android.os.ServiceManager

# Lyric Getter's Xposed module finds and hooks the public API by class and member names.
-keep class cn.lyric.getter.api.** { *; }

# Settings search enumerates setting resources to keep new preferences discoverable. R8 must retain
# these reflected fields in minified builds.
-keepclassmembers class com.ella.music.R$string {
    public static int settings_*;
}


# FFmpeg native symbols use Java_androidx_media3_decoder_ffmpeg_* names.
-keep class androidx.media3.decoder.ffmpeg.FfmpegAudioDecoder { *; }
-keep class androidx.media3.decoder.ffmpeg.FfmpegLibrary { *; }
-dontwarn androidx.media3.decoder.ffmpeg.**

# 车机版裁剪：SMB / FTP / SFTP 远程曲库与 opencc4j 繁简转换都已下线，
# 对应的 jsch / smbj / mbassador / commons-net / opencc4j 依赖不在运行时类路径里，
# 原来给它们写的 keep 规则已经是死规则，一并清掉。
#
# JVM Kerberos 与可选表达式过滤器在 Android 框架里不存在，
# -dontwarn 保留以防将来有传递依赖重新引入这些包。
-dontwarn org.ietf.jgss.**
-dontwarn javax.el.**
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
