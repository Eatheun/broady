# What R8 must keep though no code in Broady names it, and what it may not change. build.sh hands this file to R8, with
# the rules aapt2 writes for the activity and the listener in the manifest. A rule that fits nothing fails the build.

# Names stay real, so a stack trace names Broady's own classes and methods.
-dontobfuscate

# Classes stay apart, or R8 puts the methods of one class in another and a stack trace names the wrong one. A class that
# nothing uses still goes.
-keep,allowshrinking class io.github.eatheun.broady.**
-keep,allowshrinking class io.github.eatheun.kit.**

# The page of a custom card calls the bridge by name from JavaScript (BroadyBridge, and the one in CustomCard).
-keepclassmembers class * { @android.webkit.JavascriptInterface public *; }
# The web view lets a page call only methods it finds this annotation on while Broady runs.
-keepattributes RuntimeVisibleAnnotations

# The lines of a stack trace, from which build/mapping.txt tells the source line and the methods R8 put into their
# caller: about 0.5 KB.
-keepattributes SourceFile,LineNumberTable
