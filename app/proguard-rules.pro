# Danskly uses no reflection-based serialization; the default Android rules are enough for its own code.
# OkHttp ships its own consumer rules.

# ML Kit text recognition ("Слова з фото"): its native recognizer reads Java classes and fields by name,
# so R8 must not rename or remove them. Without these rules every photo failed in release builds with
# "Attempt to read from field ... on a null object reference".
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
