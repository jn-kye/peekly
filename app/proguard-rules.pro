# Peekly ProGuard / R8 rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.peekly.app.domain.model.** { *; }
-keep class com.peekly.app.data.backup.** { *; }
-keep class com.peekly.app.widget.** { *; }
