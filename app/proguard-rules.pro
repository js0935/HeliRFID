# Keep NFC related classes
-keep class android.nfc.** { *; }
-keep class com.helirfid.app.** { *; }
# 工具箱用 Class.forName("com.helirfid.<Activity>") 動態啟動（ToolCatalog / 貼卡選單），避免 release 混淆後找不到
-keep class com.helirfid.*Activity { *; }
