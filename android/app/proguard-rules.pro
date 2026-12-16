# ──────────────────────────────────────────────────────────────────────────────
# Bouncer — ProGuard / R8 Rules
# ──────────────────────────────────────────────────────────────────────────────

# ── Reflection attributes ─────────────────────────────────────────────────────
# Retrofit is gone; these attributes stay because Gson (Appwrite SDK) and kotlinx.serialization
# read generic signatures and annotations at runtime.
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes AnnotationDefault

# Ignore annotation used for build tooling.
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Ignore JSR 305 annotations for embedding nullability information.
-dontwarn javax.annotation.**

# ── Gson ──────────────────────────────────────────────────────────────────────
# Only the JSON *tree* API is still used (JsonObject/JsonParser, in the scrapers). That is not
# reflective over app classes, so the model keeps that used to live here are gone:
#   -keep class com.tanush.bouncer.models.** { *; }
#   -keep class com.tanush.bouncer.network.*Dto { *; }
# Serialization moved to kotlinx.serialization, whose serializers are generated at compile time
# and need no reflection. Signature is still needed for generic type information at runtime.
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**

# ── Appwrite SDK ──────────────────────────────────────────────────────────────
# The SDK used to deserialize with reflective Gson — every Realtime frame went through
# `Gson.fromJson` in `io.appwrite.services.Realtime$AppwriteWebSocketListener.onMessage` — and
# sdk-for-android 25.1.0 shipped **no consumer ProGuard rules** (verified: the AAR contained no
# proguard.txt). R8 therefore saw no constructor call for the model classes, made them abstract,
# and the first Realtime message killed the process:
#
#   Abstract classes can't be instantiated! ... Class name: io.appwrite.models.RealtimeResponse
#
# This is release-only and invisible to every gate the project has: it compiles, all 646 unit tests
# pass, lint and detekt are clean. It was found by installing the minified APK on a device and
# opening the app. No rule for `io.appwrite` has ever existed here, so this is not fallout from
# dropping the app's own Gson keeps — the app has no reflective Gson left at all.
#
# Since 29.0.0 the SDK builds Realtime frames and response models from parsed maps
# (`RealtimeResponse.from`, `Row.from`, …) rather than reflective Gson, and its changelog says
# Realtime events and errors now arrive under R8. It still ships no keep for its models (32.0.0's
# proguard.txt covers only its shaded MQTT client), and the changelog does not say every model is
# reflection-free, so this keep stays until a minified build proves otherwise. Enums are kept
# alongside the models because Gson matches enum constants by field name, which R8 renames.
-keep class io.appwrite.models.** { *; }
-keep class io.appwrite.enums.** { *; }

# `Query` and `Operator` used to serialise THEMSELVES with the same reflective Gson over their
# private fields, so a minified build sent `{"a":"orderDesc",...}` and every query failed with
# `Invalid query method:`. The keeps that patched it are gone: since 29.0.0 both serialise through
# `toMap()` — `toJson()` is `toMap().toJson()` over string keys, verified in the 32.0.0 sources —
# and the changelog lists "Query and Operator serialize correctly under R8". Verify on the next
# minified build that a query still reaches Appwrite with its `method` key.

# ── Jsoup ─────────────────────────────────────────────────────────────────────
# Jsoup takes no reflection: the one thing it needs is its entity tables, loaded as resources
# relative to org.jsoup.nodes, so that package keeps its name. A blanket keep of every Jsoup class
# stopped R8 shrinking or inlining any of it, which is dex that ART 11 verifies at every cold start.
-keeppackagenames org.jsoup.nodes
-dontwarn com.google.re2j.**
-dontwarn org.jspecify.**

# ── OkHttp ────────────────────────────────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**

# ── Coil ──────────────────────────────────────────────────────────────────────

# ── Kotlin Serialization ─────────────────────────────────────────────────────
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ── Sentry ────────────────────────────────────────────────────────────────────
# The SDK ships its own consumer rules; a keep of the whole of io.sentry blocked shrinking for it.
-dontwarn io.sentry.**

# ── Kotlin Coroutines ─────────────────────────────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ── General ───────────────────────────────────────────────────────────────────
# `-keep class com.tanush.bouncer.** { *; }` used to sit here. It kept every class, field and
# method in the application package, so `isMinifyEnabled = true` and proguard-android-optimize.txt
# were both cosmetic: nothing of ours was shrunk, obfuscated or inlined, across 400 Kotlin files.
# It existed for reflective Gson, which is gone. Do not reintroduce it — reach for a targeted keep,
# or @Keep on the specific type.
#
# Reflection roots that DO still need keeping are declared where they belong: manifest-registered
# components and WorkManager workers are kept by AGP's own rules, and kotlinx.serialization ships
# its own consumer rules.
