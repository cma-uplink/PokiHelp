# kotlinx.serialization: keep generated $$serializer classes, Companion objects and serializer() accessors for app models.
-keep,includedescriptorclasses class app.pokihelp.**$$serializer { *; }
-keepclassmembers class app.pokihelp.** { *** Companion; }
-keepclasseswithmembers class app.pokihelp.** { kotlinx.serialization.KSerializer serializer(...); }
