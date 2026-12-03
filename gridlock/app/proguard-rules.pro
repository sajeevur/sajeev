# The app uses no reflection, serialization libraries or dynamic loading, so R8's defaults are enough.
# Strip debug logging from release builds.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
}
