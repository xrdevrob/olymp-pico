# Keep rules of com.pico.spatial.core:core:6.1.9 and com.pico.spatial.foundation:foundation:6.1.9,
# copied verbatim from their AARs (proguard.txt) except for one line each:
#     -keep class kotlin.** { *; }
# which kept the whole Kotlin standard library (about 0.9 MB of dex) in the app. It is the
# "library project" recipe for publishing a Kotlin library; an app does not need it. No PICO class
# reaches the stdlib by name (the SDK has no native methods; it talks to the system over Binder), and
# the stdlib's own consumer rules cover what it looks up itself (kotlin.Metadata stays kept below).
# app/build.gradle.kts ignores the two AARs' rules (optimization.keepRules.ignoreFrom) and reads this
# file instead. When the Spatial SDK version changes, copy their proguard.txt again.

# ---- com.pico.spatial.core:core:6.1.9
-optimizationpasses 5
-dontusemixedcaseclassnames
-verbose

# For Kotlin library
# Keep Kotlin's metadata for Kotlin library.
# See https://www.guardsquare.com/manual/languages/kotlin#library-projects
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings {
    *;
}

# See https://www.guardsquare.com/manual/configuration/attributes
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,*Annotation*,EnclosingMethod

# For SDK itself
## Keep the origin package name to avoid kotlinc to generate inner classes with different packages
## and it might cause downstream's double-obsfucation issues.
-keeppackagenames com.pico.spatial.core
-keeppackagenames com.pico.spatial.core.**

## Keep BuildConfig
-keepclasseswithmembers class com.pico.spatial.core.BuildConfig { *; }

## Keep all public fields/methods of the public class that is marked by Keep.
-keep @com.pico.spatial.core.annotation.Keep class * {
    public protected *;
    public protected private <init>(...);
    native <methods>;
}

-keepclassmembers public class * extends com.pico.spatial.core.ecs.System {
   public <init>(...);
}

-keepclassmembers public class * extends com.pico.spatial.core.ecs.Component {
   public <init>(...);
}

## Keep all classes in internal API jars
-dontwarn android.content.SpaceIntent
-dontwarn android.media.SpatialAudioTrack
-dontwarn android.media.SpatialAudioTrack$SpatializationMode
-dontwarn android.view.SpaceWindowManager
-dontwarn android.view.ISpaceWindowAttributes
-dontwarn com.pico.api.app.**
-dontwarn com.spatial.app.**
-dontwarn android.view.**
-dontwarn android.app.**
-dontwarn android.os.**
-dontwarn android.graphics.**
-keep class android.** { *; }
-keep class android.app.** { *; }
-keep class com.pico.api.** { *; }
-keep class com.pico.util.** { *; }
-keep class com.spatial.app.** { *; }
-keep class com.pico.spatial.core.container.SpatialViewEventManager$** { *; }
-keep class com.pico.spatial.core.container.ContainerResizeType$Companion { *; }
-keep class com.pico.spatial.core.thread.ThreadFactory { *; }
-keep class com.pico.spatial.core.thread.ThreadFactory$Companion { *; }

# ---- com.pico.spatial.foundation:foundation:6.1.9
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings {
    *;
}

# See https://www.guardsquare.com/manual/configuration/attributes
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,*Annotation*,EnclosingMethod

# For SDK itself
## Keep the origin package name to avoid kotlinc to generate inner classes with different packages
## and it might cause downstream's double-obsfucation issues.
-keeppackagenames com.pico.spatial.core
-keeppackagenames com.pico.spatial.core.**

## Keep math library
-keeppackagenames com.pico.spatial.core.math
-keep class com.pico.spatial.core.math.** { *; }

## Keep internal-use library
-keeppackagenames com.pico.spatial.core.internal
-keep class com.pico.spatial.core.internal.** { *; }

## Keep json library
-keep class com.pico.spatial.core.json.annotations.** { public <methods>; protected <methods>; }
-keep class com.pico.spatial.core.json.api.** { public <methods>; protected <methods>; }
-keep class com.pico.spatial.core.json.internal.JsonUtils { public <methods>; protected <methods>; }
-keep class com.pico.spatial.core.json.internal.JsonDecoder { public <methods>; protected <methods>; }

## Keep annotations for APIs
-keeppackagenames com.pico.spatial.core.annotation
-dontwarn com.pico.spatial.core.annotation.Keep
-keep class com.pico.spatial.core.annotation.Keep
-keepclasseswithmembers class com.pico.spatial.core.annotation.Keep { *; }
-dontwarn com.pico.spatial.core.annotation.ApiStatus
-keep class com.pico.spatial.core.annotation.ExperimentalSpatialApi

## Keep all class' name that are marked by Keep.
-keepnames @com.pico.spatial.core.annotation.Keep class *

## Keep all class members that are marked by Keep.
-keepclassmembers class * {
    @com.pico.spatial.core.annotation.Keep *;
}

## Keep all public fields/methods of the public class that is marked by Keep.
-keep @com.pico.spatial.core.annotation.Keep class * {
    public protected *;
    public protected private <init>(...);
    native <methods>;
}

## Keep all classes in internal API jars
-dontwarn android.content.SpaceIntent
-dontwarn android.view.SpaceWindowManager
-dontwarn android.view.ISpaceWindowAttributes
-dontwarn android.os.SpaceBuild
-dontwarn com.pico.api.app.**
-dontwarn com.spatial.app.**
-dontwarn android.view.**
-dontwarn android.app.**
-dontwarn com.pico.spatial.foundation.**
-keep class android.** { *; }
-keep class android.app.** { *; }
-keep class com.pico.api.** { *; }
-keep class com.pico.util.** { *; }
-keep class com.spatial.app.** { *; }
-keep class com.pico.spatial.foundation.** { *; }
-keep class com.pico.spatial.core.applog.** { *; }
