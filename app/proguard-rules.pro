# Only persisted records require stable JSON field names.
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod
-keep class team.notefold.domain.** { <fields>; <init>(...); }
-keepclassmembers enum team.notefold.domain.** { *; }
-keep interface team.notefold.data.ChatEndpoint { *; }
-keep class team.notefold.data.ClientConfig { <fields>; <init>(...); }
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class team.notefold.data.NoteDatabase_Impl { *; }
