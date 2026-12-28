# R8 only removes unused code. Names, classes and line numbers stay as they are, so crash reports are readable without a
# mapping file, which we can't upload (see build.gradle.kts).
-dontobfuscate
-dontoptimize
-keepattributes SourceFile,LineNumberTable

# Sign in with Google: Credential Manager finds its Play services part by name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
