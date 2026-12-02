# Room generated code keeps working under R8 by default.
-keep class com.dimple.journal.data.** { *; }
-keepclassmembers class * extends androidx.work.ListenableWorker { <init>(...); }
