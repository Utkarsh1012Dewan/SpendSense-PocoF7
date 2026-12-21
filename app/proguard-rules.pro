# Keep Room entities, database implementations, and enum converters intact under R8
-keep class com.spendsense.poco.data.db.** { *; }
-keep class com.spendsense.poco.domain.parser.** { *; }
-keep class com.spendsense.poco.SpendSenseApp { *; }
-keep class com.spendsense.poco.MainActivity { *; }
-keep class com.spendsense.poco.sms.GoogleMessagesListenerService { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
