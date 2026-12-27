package com.helirfid;

/** 一筆 NDEF 記錄（卡片模擬用） */
public class NdefItem {

    public static final int TYPE_TEXT = 1;
    public static final int TYPE_URL = 2;
    public static final int TYPE_PHONE = 3;
    public static final int TYPE_SMS = 4;

    public int type = TYPE_TEXT;
    public String value = "";

    public NdefItem() {}

    public NdefItem(int type, String value) {
        this.type = type;
        this.value = value == null ? "" : value;
    }

    public String typeName() {
        switch (type) {
            case TYPE_URL: return "網址";
            case TYPE_PHONE: return "電話";
            case TYPE_SMS: return "簡訊";
            default: return "文字";
        }
    }

    @Override
    public String toString() {
        return typeName() + ": " + value;
    }
}
