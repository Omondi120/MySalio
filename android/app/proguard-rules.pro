# MySalio release shrinking (R8).
# Nothing extra is needed today: JSON is read with Android's own org.json (no reflection), and Compose and the
# AndroidX libraries ship their own rules. Add -keep rules here only for code reached by reflection.

# Keep line numbers in crash reports, without the source file names
-keepattributes LineNumberTable
-renamesourcefileattribute SourceFile
