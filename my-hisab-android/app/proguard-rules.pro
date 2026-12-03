-keep class com.myhisab.app.** { *; }
-keep enum com.myhisab.app.domain.model.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}
-keepattributes Signature,InnerClasses,EnclosingMethod
-dontwarn org.json.**
