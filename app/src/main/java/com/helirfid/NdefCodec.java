package com.helirfid;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * NDEF 記錄編碼／解碼（純 Java，可單元測試）。
 * 支援：文字（TNF_WELL_KNOWN + RTD_TEXT，含語言碼）、網址（RTD_URI 前綴表）、電話（tel:）、簡訊（sms:）。
 */
public final class NdefCodec {

    private NdefCodec() {}

    public static final int TNF_WELL_KNOWN = 0x01;

    private static final String[] URI_PREFIX = {
            "", "http://www.", "https://www.", "http://", "https://", "tel:", "mailto:",
            "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://", "sftp://", "smb://", "nfs://",
            "ftp://", "dav://", "news:", "telnet://", "imap:", "rtsp://", "urn:", "pop:", "sip:",
            "sips:", "tftp:", "btspp://", "btl2cap://", "btgoep://", "tcpobex://", "irdaobex://",
            "file://", "urn:epc:id:", "urn:epc:tag:", "urn:epc:pat:", "urn:epc:raw:", "urn:epc:", "urn:nfc:"
    };

    public static final String DEFAULT_LANG = "zh";

    /** RTD_URI 前綴表：index → 前綴字串（超出範圍回 ""） */
    public static String uriPrefixAt(int idx) {
        return idx >= 0 && idx < URI_PREFIX.length ? URI_PREFIX[idx] : "";
    }

    public static int uriPrefixCount() {
        return URI_PREFIX.length;
    }

    /** 找出字串最長命中的 URI 前綴 index（找不到回 0） */
    public static int bestUriPrefix(String uri) {
        if (uri == null) return 0;
        int best = 0;
        for (int i = 1; i < URI_PREFIX.length; i++) {
            if (uri.startsWith(URI_PREFIX[i]) && URI_PREFIX[i].length() > URI_PREFIX[best].length()) best = i;
        }
        return best;
    }

    // ── 單筆編碼 ────────────────────────────────────────

    public static byte[] encodeRecord(NdefItem item, boolean first, boolean last) {
        byte[] type;
        byte[] payload;
        if (item.type == NdefItem.TYPE_URL || item.type == NdefItem.TYPE_PHONE || item.type == NdefItem.TYPE_SMS) {
            type = new byte[]{'U'};
            payload = encodeUriPayload(item);
        } else {
            type = new byte[]{'T'};
            payload = encodeTextPayload(item.value, DEFAULT_LANG);
        }
        return buildRecord(type, payload, first, last);
    }

    private static byte[] encodeTextPayload(String text, String lang) {
        byte[] langB = (lang == null ? "" : lang).getBytes(StandardCharsets.US_ASCII);
        byte[] textB = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        // status byte：bit7=0（UTF-8），低 6 bits = 語言碼長度
        bo.write(langB.length & 0x3F);
        bo.write(langB, 0, langB.length);
        bo.write(textB, 0, textB.length);
        return bo.toByteArray();
    }

    private static byte[] encodeUriPayload(NdefItem item) {
        String uri;
        if (item.type == NdefItem.TYPE_PHONE) {
            uri = "tel:" + item.value.replaceAll("[^0-9+]", "");
        } else if (item.type == NdefItem.TYPE_SMS) {
            String[] p = item.value.split("\\|", 2);
            uri = "sms:" + p[0] + (p.length > 1 && !p[1].isEmpty() ? "?body=" + p[1] : "");
        } else {
            String v = item.value;
            uri = (v.startsWith("http://") || v.startsWith("https://") || v.startsWith("tel:")
                    || v.startsWith("sms:") || v.startsWith("mailto:") || v.contains("://")) ? v : "https://" + v;
        }
        int prefix = 0;
        for (int i = 1; i < URI_PREFIX.length; i++) {
            if (uri.startsWith(URI_PREFIX[i]) && URI_PREFIX[i].length() > URI_PREFIX[prefix].length()) prefix = i;
        }
        String rest = uri.substring(URI_PREFIX[prefix].length());
        byte[] restB = rest.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[1 + restB.length];
        out[0] = (byte) prefix;
        System.arraycopy(restB, 0, out, 1, restB.length);
        return out;
    }

    private static byte[] buildRecord(byte[] type, byte[] payload, boolean first, boolean last) {
        boolean shortRecord = payload.length < 256;
        int header = TNF_WELL_KNOWN;
        if (first) header |= 0x80;   // MB
        if (last) header |= 0x40;    // ME
        if (shortRecord) header |= 0x10;   // SR

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        bo.write(header);
        bo.write(type.length);
        if (shortRecord) {
            bo.write(payload.length);
        } else {
            bo.write((payload.length >>> 24) & 0xFF);
            bo.write((payload.length >>> 16) & 0xFF);
            bo.write((payload.length >>> 8) & 0xFF);
            bo.write(payload.length & 0xFF);
        }
        bo.write(type, 0, type.length);
        bo.write(payload, 0, payload.length);
        return bo.toByteArray();
    }

    // ── 整則訊息 ────────────────────────────────────────

    public static byte[] encodeMessage(List<NdefItem> items) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (items == null || items.isEmpty()) return new byte[0];
        for (int i = 0; i < items.size(); i++) {
            byte[] r = encodeRecord(items.get(i), i == 0, i == items.size() - 1);
            bo.write(r, 0, r.length);
        }
        return bo.toByteArray();
    }

    public static List<NdefItem> decodeMessage(byte[] msg) {
        List<NdefItem> out = new ArrayList<>();
        if (msg == null || msg.length < 3) return out;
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
            if (i + typeLen + idLen + payloadLen > msg.length) break;
            byte[] type = new byte[typeLen];
            System.arraycopy(msg, i, type, 0, typeLen);
            i += typeLen + idLen;
            byte[] payload = new byte[payloadLen];
            System.arraycopy(msg, i, payload, 0, payloadLen);
            i += payloadLen;

            NdefItem item = decodeRecord(tnf, type, payload);
            if (item != null) out.add(item);
            if ((header & 0x40) != 0) break;   // ME
        }
        return out;
    }

    private static NdefItem decodeRecord(int tnf, byte[] type, byte[] payload) {
        if (type == null || type.length == 0) return null;
        String t = new String(type, StandardCharsets.US_ASCII);
        if ("T".equals(t) && payload.length >= 1) {
            int status = payload[0] & 0xFF;
            int langLen = status & 0x3F;
            int off = 1 + langLen;
            if (off > payload.length) return null;
            String text = new String(payload, off, payload.length - off, StandardCharsets.UTF_8);
            return new NdefItem(NdefItem.TYPE_TEXT, text);
        }
        if ("U".equals(t) && payload.length >= 1) {
            int prefix = payload[0] & 0xFF;
            String pre = prefix >= 0 && prefix < URI_PREFIX.length ? URI_PREFIX[prefix] : "";
            String rest = new String(payload, 1, payload.length - 1, StandardCharsets.UTF_8);
            String uri = pre + rest;
            if (uri.startsWith("tel:")) return new NdefItem(NdefItem.TYPE_PHONE, uri.substring(4));
            if (uri.startsWith("sms:")) {
                String body = uri.substring(4);
                int q = body.indexOf("?body=");
                if (q >= 0) body = body.substring(0, q) + "|" + body.substring(q + 6);
                return new NdefItem(NdefItem.TYPE_SMS, body);
            }
            return new NdefItem(NdefItem.TYPE_URL, uri);
        }
        return new NdefItem(NdefItem.TYPE_TEXT, t + ":" + NfcUid.hex(payload));
    }

    // ── 偏好設定用字串（純函式，方便測試）──────────────

    /** 記錄清單 → 字串（每行 type\tvalue，\n 轉義） */
    public static String itemsToPref(List<NdefItem> items) {
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (NdefItem it : items) {
            if (it == null || it.value == null || it.value.isEmpty()) continue;
            sb.append(it.type).append('\t')
                    .append(it.value.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t"))
                    .append('\n');
        }
        return sb.toString();
    }

    public static List<NdefItem> prefToItems(String pref) {
        List<NdefItem> out = new ArrayList<>();
        if (pref == null || pref.isEmpty()) return out;
        for (String line : pref.split("\n")) {
            if (line.trim().isEmpty()) continue;
            String[] p = line.split("\t", 2);
            if (p.length < 2) continue;
            int type;
            try {
                type = Integer.parseInt(p[0].trim());
            } catch (Exception e) {
                continue;
            }
            String v = p[1].replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\");
            if (v.isEmpty()) continue;
            out.add(new NdefItem(type, v));
        }
        return out;
    }
}
