# Giữ mã của Tau (cầu nối WebView, dịch vụ, receiver gọi bằng tên)
-keep class com.cuatoi.app.** { *; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-keepattributes *Annotation*,SourceFile,LineNumberTable
-dontwarn **
# ký bằng khoá mới từ GitHub Secrets
