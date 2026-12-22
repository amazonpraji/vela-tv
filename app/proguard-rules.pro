# Vela TV release (R8) rules.

# Keep file names and line numbers so Play Console can deobfuscate crash reports
# with the mapping.txt that is uploaded together with the App Bundle.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Enum names are persisted in SharedPreferences, the EPG cache and JSON
# (PlaylistKind, VideoScaleMode). Keep values(), valueOf() and name().
-keepclassmembers enum dev.velatv.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public java.lang.String name();
}

# Optional TLS providers referenced by OkHttp that are not bundled with Vela TV.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
