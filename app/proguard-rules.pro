# ViewPager looks up this inherited annotation to identify the tab strip.
-keepattributes RuntimeVisibleAnnotations
-keep @interface android.support.v4.view.ViewPager$DecorView
-keep,allowobfuscation class android.support.v4.view.PagerTitleStrip
-keep class android.support.v4.view.PagerTabStrip
