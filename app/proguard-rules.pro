# DiscoverBounds resolves the public Window Extensions API by class and member name so it can
# retain the split-host fallback on devices whose extension implementation differs. R8 cannot
# infer these references from the strings used by Class.forName/getMethod/Proxy.
-keep class androidx.window.extensions.** { *; }

# Android manifest components and directly constructed widget-host classes are traced by AGP/R8.
# Layout and backup persistence use org.json with explicit keys, so there are no model classes
# that require broad reflection or serialization keep rules.

# LauncherState.copy(...) passes every field in a large register range. When R8 inlined these copies
# into MainActivity's setContent lambda on 27 Oct 2026, it needed 307 registers and produced broken moves
# (tools/check-dex-registers.py). Keep each copy in its own method while allowing renaming and removal.
-keepclassmembers,allowobfuscation,allowshrinking class com.novicedata.twin.FocusPages {
    com.novicedata.twin.LauncherState effective(com.novicedata.twin.LauncherState);
}
-keepclassmembers,allowobfuscation,allowshrinking class com.novicedata.twin.LauncherModelKt {
    com.novicedata.twin.LauncherState withSolidGlass(com.novicedata.twin.LauncherState);
}
