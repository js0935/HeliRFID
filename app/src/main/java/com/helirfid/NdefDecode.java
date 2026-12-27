package com.helirfid;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * NDEF 解碼（純 Java，可單元測試）：
 * NDEF 位元組 → 記錄清單（text 保留語言碼、uri 用前綴表還原、其他 TNF 顯示 hex）。
 *
 * 容錯：任何壞資料（null／空／截斷／長度爆掉）都不丟例外，回傳已解出的部分。
 */
public final class NdefDecode {

    private NdefDecode() {}

    public static final String KIND_TEXT = "text";
    public static final String KIND_URI = "uri";
    public static final String KIND_OTHER = "other";

    public static class Record {
        public int tnf;
        public String type = "";     // 型別字串（T / U / 其他 ASCII）
        public String kind = KIND_OTHER;
        public String lang = "";     // text 記錄的語言碼
        public String value = "";    // text 內容 / 還原後的 URI / 其他 = payload hex
        public String rawHex = "";   // payload 原始 hex
    }

    /**
     * 解碼整則 NDEF 訊息。不丟例外。
     */
    public static List<Record> decode(byte[] msg) {
        List<Record> out = new ArrayList<>();
        if (msg == null || msg.length < 3) return out;
        try {
            int i = 0;
            while (i < msg.length) {
                int header = msg[i++] & 0xFF;
                boolean sr = (header & 0x10) != 0;
                boolean il = (header & 0x08) != 0;
                int tnf = header & 0x07;
                if (i >= msg.length) break;
                int typeLen = msg[i++] & 0xFF;
                int payloadLen;
                if (sr) {
                    if (i >= msg.length) break;
                    payloadLen = msg[i++] & 0xFF;
                } else {
                    if (i + 4 > msg.length) break;
                    payloadLen = ((msg[i] & 0xFF) << 24) | ((msg[i + 1] & 0xFF) << 16)
                            | ((msg[i + 2] & 0xFF) << 8) | (msg[i + 3] & 0xFF);
                    i += 4;
                }
                int idLen = 0;
                if (il) {
                    if (i >= msg.length) break;
                    idLen = msg[i++] & 0xFF;
                }
                if (payloadLen < 0) break;     // 長度爆掉（> 2^31）→ 視為壞資料
                long need = (long) typeLen + idLen + payloadLen;
                if (need < 0 || i + need > msg.length) break;
                byte[] type = new byte[typeLen];
                System.arraycopy(msg, i, type, 0, typeLen);
                i += typeLen + idLen;
                byte[] payload = new byte[payloadLen];
                System.arraycopy(msg, i, payload, 0, payloadLen);
                i += payloadLen;

                Record r = decodeRecord(tnf, type, payload);
                if (r != null) out.add(r);
                if ((header & 0x40) != 0) break;   // ME
            }
        } catch (Exception e) {
            // 容錯：回傳已解出的部分
        }
        return out;
    }

    private static Record decodeRecord(int tnf, byte[] type, byte[] payload) {
        if (payload == null) payload = new byte[0];
        if (type == null || type.length == 0) {
            if (payload.length == 0) return null;   // 空記錄（TNF 0，無型別無內容）→ 略過
        }
        Record r = new Record();
        r.tnf = tnf;
        r.type = type == null ? "" : new String(type, StandardCharsets.US_ASCII);
        r.rawHex = NfcUid.hex(payload);

        if (tnf == NdefCodec.TNF_WELL_KNOWN && "T".equals(r.type) && payload.length >= 1) {
            int status = payload[0] & 0xFF;
            boolean utf16 = (status & 0x80) != 0;
            int langLen = status & 0x3F;
            int off = 1 + langLen;
            if (off <= payload.length) {
                r.kind = KIND_TEXT;
                r.lang = new String(payload, 1, langLen, StandardCharsets.US_ASCII);
                r.value = new String(payload, off, payload.length - off,
                        utf16 ? StandardCharsets.UTF_16 : StandardCharsets.UTF_8);
                return r;
            }
        }
        if (tnf == NdefCodec.TNF_WELL_KNOWN && "U".equals(r.type) && payload.length >= 1) {
            int prefix = payload[0] & 0xFF;
            String pre = NdefCodec.uriPrefixAt(prefix);
            String rest = new String(payload, 1, payload.length - 1, StandardCharsets.UTF_8);
            r.kind = KIND_URI;
            r.value = pre + rest;
            return r;
        }
        // 其他 TNF / 型別：顯示 hex
        r.kind = KIND_OTHER;
        r.value = r.rawHex;
        return r;
    }

    /** 給 UI 顯示的多行文字 */
    public static String describe(List<Record> records) {
        if (records == null || records.isEmpty()) return "（無 NDEF 記錄）";
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Record r : records) {
            if (n > 0) sb.append('\n');
            n++;
            sb.append(n).append(". ");
            if (KIND_TEXT.equals(r.kind)) {
                sb.append("文字");
                if (r.lang != null && !r.lang.isEmpty()) sb.append(" [").append(r.lang).append(']');
                sb.append(' ').append(r.value);
            } else if (KIND_URI.equals(r.kind)) {
                sb.append("網址 ").append(r.value);
            } else {
                sb.append("其他 TNF=").append(r.tnf);
                if (r.type != null && !r.type.isEmpty()) sb.append(" type=").append(r.type);
                sb.append(' ').append(r.value);
            }
        }
        return sb.toString();
    }
}
