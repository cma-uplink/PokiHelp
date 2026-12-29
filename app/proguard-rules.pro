# kotlinx.serialization: keep generated $$serializer classes, Companion objects and serializer() accessors for app models.
-keep,includedescriptorclasses class app.pokihelp.**$$serializer { *; }
-keepclassmembers class app.pokihelp.** { *** Companion; }
-keepclasseswithmembers class app.pokihelp.** { kotlinx.serialization.KSerializer serializer(...); }

# WorkManager (pulled in by Glance) creates its Room database by reflection (Class.newInstance on WorkDatabase_Impl).
# Its own 2.7.1 rules keep the class but not the no-arg constructor, so R8 full mode removed it and 0.18.0 crashed on launch.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Glance makes a widget's tap action by its class name; its own rule keeps the class but not the no-arg constructor.
-keepclassmembers class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }
