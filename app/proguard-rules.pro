## Rules for NewPipeExtractor (from official README)
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**

## OkHttp / Rhino warnings
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
