package com.helirfid;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 方向 AO：HCE 自訂 AID／APDU 腳本的可直接使用預設範本（純 Java，可單元測試）。
 * 選取範本只填入編輯區，不自動儲存或註冊 AID。
 */
public class ApduTemplates {

    public static class Template {
        public final String name;
        public final String note;
        public final String aidHex;
        public final String script;

        public Template(String name, String note, String aidHex, String script) {
            this.name = name;
            this.note = note;
            this.aidHex = aidHex;
            this.script = script;
        }
    }

    private static final List<Template> TEMPLATES = Collections.unmodifiableList(Arrays.asList(
            new Template(
                    "NDEF Type 4 基本",
                    "選 NDEF App、選 CC 檔、讀 CC（回應可自行改）",
                    "D2760000850101",
                    "# 選 NDEF Tag Application\n"
                            + "00A4040007D2760000850101=9000\n"
                            + "# 選 CAPABILITY CONTAINER（E103）\n"
                            + "00A4000C02E103=9000\n"
                            + "# 讀 CC\n"
                            + "00B000000F=9000"),
            new Template(
                    "EMV 支付（Visa AID）",
                    "選 Visa AID 與 GPO 示範",
                    "A0000000031010",
                    "# 選 Visa AID\n"
                            + "00A4040007A0000000031010=9000\n"
                            + "# GET PROCESSING OPTIONS（範例回應）\n"
                            + "80A8000002830000=9000"),
            new Template(
                    "ISO 7816 通用選卡",
                    "自訂 AID 起手式",
                    "A0000006472F0001",
                    "# 選卡（AID 可改成自己的 5–16 bytes）\n"
                            + "00A4040008A0000006472F0001=9000\n"
                            + "# 讀取二進位範例\n"
                            + "00B0000010=9000"),
            new Template(
                    "門禁自訂 AID 起手式",
                    "自訂門禁指令範例",
                    "F001020304050607",
                    "# 選自訂 AID\n"
                            + "00A4040008F001020304050607=9000\n"
                            + "# 自訂指令範例\n"
                            + "8050000004=9000")
    ));

    /** 全部預設範本（不可修改清單；每次呼叫內容一致） */
    public static List<Template> all() {
        return TEMPLATES;
    }

    /** 依名稱完全相符尋找範本；null 或找不到回 null */
    public static Template findByName(String name) {
        if (name == null) return null;
        for (Template t : TEMPLATES) {
            if (t.name.equals(name)) return t;
        }
        return null;
    }
}
