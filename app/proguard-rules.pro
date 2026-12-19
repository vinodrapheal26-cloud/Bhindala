# ==============================================================================
# Bhindla (भिंडला) R8 / ProGuard Configuration
# Keeps reflection, JNI, Firestore POJOs, Auth, WebRTC, WebView JS Bridge, Room,
# and Compose UI intact while allowing full R8 code & resource shrinking.
# ==============================================================================

# Preserve metadata required for Kotlin reflection, generic signatures, annotations,
# and readable crash stack traces.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ==============================================================================
# 1. Firebase Firestore Models & Serialization
# ==============================================================================
# Firestore serializes/deserializes Kotlin data classes via reflection (fields,
# getters, setters, default no-arg constructors). Keep all model classes intact.
-keep class com.example.data.model.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.DocumentId <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.ServerTimestamp <methods>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keep class com.google.firebase.Timestamp { *; }
-keep class com.google.firebase.firestore.DocumentReference { *; }
-keep class com.google.firebase.firestore.GeoPoint { *; }

# ==============================================================================
# 2. Firebase Auth, Google Sign-In & Jetpack Credential Manager
# ==============================================================================
# Keep dynamically loaded Credential Manager Play Services provider & Google ID token parser.
-keep class androidx.credentials.playservices.CredentialProviderPlayServicesImpl { *; }
-keep class com.google.android.libraries.identity.googleid.GoogleIdTokenCredential { *; }
-keep class com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption { *; }
-keep class com.google.android.libraries.identity.googleid.GetGoogleIdOption { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**
-dontwarn com.google.android.gms.auth.api.identity.**

# ==============================================================================
# 3. WebRTC Native JNI & Video Rendering (Divyadrishti Calls & Watch Together)
# ==============================================================================
# Native libjingle_peerconnection_so.so invokes org.webrtc classes and methods
# directly via JNI, and view_webrtc_surface.xml inflates SurfaceViewRenderer.
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# ==============================================================================
# 4. WebView JavaScript Interface (YouTube Watch Together Sync Bridge)
# ==============================================================================
-keepattributes JavascriptInterface
-keepclasseswithmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ==============================================================================
# 5. Room Local Database & Entities
# ==============================================================================
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.example.data.local.** { *; }
-dontwarn androidx.room.paging.**

# ==============================================================================
# 6. Kotlin Coroutines & App BuildConfig
# ==============================================================================
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keep class com.example.BuildConfig { *; }

# ==============================================================================
# 7. Standard Safe Warnings Suppression for Optional Transitive Classes
# ==============================================================================
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn sun.misc.Unsafe
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn kotlin.annotations.jvm.**

# ==============================================================================
# 8. Firebase AI Logic & App Check (Syllabus Photo/PDF Digitalization)
# ==============================================================================
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.firebase.ai.**
-dontwarn com.google.firebase.appcheck.**
-dontwarn io.ktor.**

