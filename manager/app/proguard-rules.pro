-keep class me.weishu.kernelsu.Natives { *; }
-keep class me.weishu.kernelsu.Natives$** { *; }
-keep class me.weishu.kernelsu.IKsuInterface { *; }
-keep class me.weishu.kernelsu.IKsuInterface$** { *; }
-keep class me.weishu.kernelsu.ui.KsuService { *; }
-keep class me.weishu.kernelsu.ui.KsuService$** { *; }
-keep class rikka.parcelablelist.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-dontwarn org.lsposed.**
