-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keepclassmembers class net.zetetic.database.sqlcipher.SQLiteConnection {
    native <methods>;
}

-keep class net.zetetic.database.sqlcipher.SQLiteDatabase {
    public static boolean hasCodec();
}

-keep class * extends androidx.room.RoomDatabase
