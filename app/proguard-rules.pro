# The Claude SDK brings its own shrinker rules. It also names a few things that Android lacks
# and that this app never reaches.
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn com.sun.management.**

# Only named by an annotation inside OpenTelemetry, which the SDK depends on.
-dontwarn com.google.auto.value.**
