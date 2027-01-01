-keep class com.sudodevos.tinyasr.core.engine.TinyAsrNative { *; }
-keep class com.sudodevos.tinyasr.core.engine.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
