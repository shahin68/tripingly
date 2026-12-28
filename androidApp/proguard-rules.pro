# R8 removes unused code and optimizes the rest. Names stay as they are: the code is public anyway, and crash reports
# stay readable without uploading a mapping file.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# Sign in with Google: Credential Manager finds its Play services part by name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
