# Libraries in use (kotlinx.serialization, Media3, CameraX, OkHttp, Credential Manager) ship their own R8 rules.

# WorkManager opens its Room database through the generated *_Impl class by reflection, and R8 full
# mode strips the no-arg constructor (release crashed at startup with NoSuchMethodException).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
