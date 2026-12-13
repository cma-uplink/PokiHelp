# kotlinx.serialization keeps generated serializers via its bundled rules; nothing extra needed yet.
-keep,includedescriptorclasses class app.pokihelp.**$$serializer { *; }
-keepclassmembers class app.pokihelp.** { *** Companion; }
-keepclasseswithmembers class app.pokihelp.** { kotlinx.serialization.KSerializer serializer(...); }
