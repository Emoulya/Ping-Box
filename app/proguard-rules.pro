# SQLCipher
-keep class net.zetetic.** { *; }

# Kotlin Serialization (Nav3 NavKeys)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.pingbox.app.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.pingbox.app.ui.navigation.** {
    *** Companion;
}
