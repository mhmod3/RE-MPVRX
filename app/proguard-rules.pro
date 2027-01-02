# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
# Keep the #708 verifier workaround scoped to the affected types. Global -dontoptimize and
# -dontobfuscate disable those R8 passes for the entire app and produce 0% Android vitals scores.
# These rules intentionally prohibit optimization and renaming of the jsoup/AndroidX types involved
# in the strict-ART hierarchy failure, while the rest of the app can be optimized and obfuscated.
-keep class org.jsoup.** { *; }
-keep class androidx.compose.runtime.Latch { *; }
-keep class androidx.core.view.WindowInsetsControllerCompat* { *; }
# Sora's EventManager dispatches by exact event class, but R8 merges look-alike
# (CodeEditor, Boolean) event classes in release builds (LayoutStateChangeEvent has
# no class of its own in the 3.3.0 mapping), so receivers registered for a sibling
# event type are invoked with the wrong event instance and their bridge casts crash
# editor construction. Keep every Sora event class distinct and unmerged.
-keep class io.github.rosemoe.sora.event.** { *; }
# R8 merges OkHttp's IdnaMappingTable into the hostname canonicalization class in
# release builds and drops its `ranges` table initialization, so the first URL parse
# (for example the startup update check) dereferences a null ranges string: an NPE
# in interpreted code, or a SIGSEGV at 0x8 in JIT-compiled code (#1182;
# square/okhttp#8574). Keep the table and its singleton holder distinct and unmerged.
-keep class okhttp3.internal.idn.IdnaMappingTable { *; }
-keep class okhttp3.internal.idn.IdnaMappingTableInstanceKt { *; }
# Kotlin lambda and method-reference classes all extend kotlin.jvm.internal.Lambda and
# implement one FunctionN interface per arity, which makes them R8's favourite horizontal
# class-merging candidates. After the music-player UI removal shrank the class graph, a
# merged pair of same-arity lambda classes invoked during the first composition produced
# bytecode ART rejects at class load: java.lang.VerifyError ("Verifier rejected class ...
# 'this' argument ... not instance of ...") and the app died on launch. Keep the whole
# lambda family distinct and unmerged (names preserved, so lambda frames in crash
# reports stay readable); everything else is still shrunk, optimized and obfuscated.
#
# Two earlier pins were too narrow and the crash outlived both: the compose compiler's
# @Composable lambda block classes (FileKt$ComposableSingletons$...lambda-N) do NOT
# extend kotlin.jvm.internal.Lambda, they implement the exact kotlin FunctionN interface
# for their arity directly (a @Composable () -> Unit is a Function2<Composer, Int, Unit>,
# a (P) -> Unit composable is a Function3, ...). Pin every implementer of every
# kotlin.jvm.functions.Function* interface in one rule; the Lambda-subclass rule covers
# plain Kotlin lambdas and the compose-internal rule covers the ComposableLambda
# machinery invoked during composition. A plain -keep (no allowoptimization) pins a
# class, and the horizontal merger refuses pinned classes.
-keep class ** extends kotlin.jvm.internal.Lambda { *; }
-keep class ** implements kotlin.jvm.functions.Function* { *; }
-keep class androidx.compose.runtime.internal.** { *; }
# Name-shape backstop: every compose block lambda is nested under a
# *ComposableSingletons* holder and every D8-synthesized Java lambda is named
# *$$ExternalSyntheticLambda*. A name rule cannot miss the way an interface rule
# can — no type resolution is involved in matching it.
-keep class **ComposableSingletons** { *; }
-keep class **$$ExternalSyntheticLambda* { *; }
-keep class **$lambda-* { *; }

# TEMPORARY kill-switch for the R8 optimizer (AGP-9-sanctioned escape hatch: "if needed,
# temporarily use -dontoptimize in a custom keep rule file"). Two release builds crashed
# on launch with java.lang.VerifyError while the first composition invoked a merged
# lambda class; even the scoped keeps above (plain -keep pins, which the horizontal
# merger is documented to refuse) left 54 ComposableSingletons lambda classes renamed in
# mapping.txt under AGP 9.6.0-alpha08 — the keep plumbing under this AGP is not behaving
# as documented. -dontoptimize disables every optimizer pass, horizontal class merging
# included, so no merged lambda bytecode can reach ART. Shrinking and obfuscation still
# run. The known tradeoff is performance/jank (the reason this file previously rejected a
# global -dontoptimize); restore proguard-android-optimize.txt behavior once the merger
# honors pins again or AGP stabilizes.
-dontoptimize

# Dump the final merged R8 configuration so CI can verify this file is actually read and
# which rules reached R8 (the probe step greps it and annotates the result).
-printconfiguration build/outputs/logs/r8-configuration.txt
# Native code resolves bridge classes, fields and callbacks by their original JNI names/signatures.
# Keep private members too; they are entry points that are invisible to R8's Java call graph.
-keep class is.xyz.mpv.** { *; }
-keep class net.mediaarea.mediainfo.lib.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class app.gyrolet.mpvrx.utils.media.MediaInfoOps {
    native <methods>;
}
-dontwarn org.xmlpull.v1.**
-dontnote org.xmlpull.v1.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

# SMBJ ProGuard Rules
# Keep SMBJ classes
-keep class com.hierynomus.smbj.** { *; }
-keep class com.hierynomus.mssmb2.** { *; }
-keep class com.hierynomus.msdtyp.** { *; }
-keep class com.hierynomus.msfscc.** { *; }
-keep class com.hierynomus.protocol.** { *; }
-keep class com.hierynomus.spnego.** { *; }
-keep class com.hierynomus.ntlm.** { *; }
-keep class com.hierynomus.security.** { *; }

# JGSS (Kerberos/SPNEGO) - Optional, not needed for basic NTLM auth
# These are used for domain authentication, which we don't use
-dontwarn org.ietf.jgss.**
-dontnote org.ietf.jgss.**

# MBassador (event bus used by SMBJ) - EL (Expression Language) is optional
-dontwarn net.engio.mbassy.dispatch.el.**
-dontnote net.engio.mbassy.dispatch.el.**
-dontwarn javax.el.**
-dontnote javax.el.**

# Keep MBassador core classes
-keep class net.engio.mbassy.** { *; }

# BouncyCastle (crypto provider used by SMBJ)
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# JSch (SFTP) resolves cipher/KEX/signature implementations reflectively from config strings
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.slf4j.**
-dontwarn com.sun.jna.**
-dontwarn org.newsclub.net.unix.**

# ASN.1 classes
-keep class com.hierynomus.asn1.** { *; }

# Keep all classes that use reflection or are loaded dynamically
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# Keep serializable classes
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# UI jank diagnostics use route class names; preserve names, not route fields or methods.
-keepnames class * implements app.gyrolet.mpvrx.presentation.Screen

# UniFFI Rust bridge (Phase 0.5): the generated bindings reach librust_re.so through JNA
# proxies and Structure subclasses (reflection), and Rust callbacks reference the generated
# callback interfaces and their method names.
-keep class app.gyrolet.mpvrx.rust.** { *; }
-keep class com.sun.jna.** { *; }
-keep interface com.sun.jna.** { *; }
-keep class * implements com.sun.jna.Library { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class * implements com.sun.jna.Callback { *; }
-dontwarn com.sun.jna.**
