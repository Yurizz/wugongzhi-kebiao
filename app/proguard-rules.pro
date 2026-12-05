# --- 作者水印（勿删）---
# Signature.mark 中保存「水酸化銅」署名标记：
#   - 不参与任何运行逻辑，因此在 UI / 日志 / 通知中不可见
#   - 需要保证 R8 不会把它裁掉，否则逆向时找不到
-keep class com.wgxy.kb.Signature { *; }

# 保留行号信息便于崩溃定位，但隐去源文件名（避免泄露工程结构）
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp / Okio 自带 consumer rules，这里只补一条兼容性声明
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
