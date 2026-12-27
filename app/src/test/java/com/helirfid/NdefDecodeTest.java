package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** NdefDecode（NDEF → 記錄清單）單元測試 */
public class NdefDecodeTest {

    @Test
    public void textRecordKeepsLanguageAndContent() {
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(
                new NdefItem(NdefItem.TYPE_TEXT, "哈囉 HeliRFID")));
        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        NdefDecode.Record r = recs.get(0);
        assertEquals(NdefDecode.KIND_TEXT, r.kind);
        assertEquals("zh", r.lang);
        assertEquals("哈囉 HeliRFID", r.value);
        assertEquals("T", r.type);
        assertEquals(NdefCodec.TNF_WELL_KNOWN, r.tnf);
        assertTrue(NdefDecode.describe(recs).contains("文字 [zh] 哈囉 HeliRFID"));
    }

    @Test
    public void uriPrefixRestored() {
        // https:// → prefix 4（NdefCodec 編碼時會拆前綴）
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(
                new NdefItem(NdefItem.TYPE_URL, "https://example.com/a")));
        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        assertEquals(NdefDecode.KIND_URI, recs.get(0).kind);
        assertEquals("https://example.com/a", recs.get(0).value);
        assertEquals("U", recs.get(0).type);

        // http:// → prefix 3
        byte[] msg2 = NdefCodec.encodeMessage(Arrays.asList(
                new NdefItem(NdefItem.TYPE_URL, "http://a.b/c?d=1")));
        assertEquals("http://a.b/c?d=1", NdefDecode.decode(msg2).get(0).value);

        // 無 scheme 會被補 https://
        byte[] msg3 = NdefCodec.encodeMessage(Arrays.asList(
                new NdefItem(NdefItem.TYPE_URL, "helirfid.example")));
        assertEquals("https://helirfid.example", NdefDecode.decode(msg3).get(0).value);
    }

    @Test
    public void phoneAndSmsAreUriKind() {
        List<NdefItem> items = new ArrayList<>();
        items.add(new NdefItem(NdefItem.TYPE_PHONE, "0912345678"));
        items.add(new NdefItem(NdefItem.TYPE_SMS, "0912345678|你好"));
        List<NdefDecode.Record> recs = NdefDecode.decode(NdefCodec.encodeMessage(items));
        assertEquals(2, recs.size());
        assertEquals(NdefDecode.KIND_URI, recs.get(0).kind);
        assertEquals("tel:0912345678", recs.get(0).value);
        assertEquals(NdefDecode.KIND_URI, recs.get(1).kind);
        assertEquals("sms:0912345678?body=你好", recs.get(1).value);
    }

    @Test
    public void multipleRecordsInOrder() {
        List<NdefItem> items = new ArrayList<>();
        items.add(new NdefItem(NdefItem.TYPE_TEXT, "one"));
        items.add(new NdefItem(NdefItem.TYPE_URL, "https://x.y/z"));
        items.add(new NdefItem(NdefItem.TYPE_TEXT, "three"));
        List<NdefDecode.Record> recs = NdefDecode.decode(NdefCodec.encodeMessage(items));
        assertEquals(3, recs.size());
        assertEquals("one", recs.get(0).value);
        assertEquals("https://x.y/z", recs.get(1).value);
        assertEquals("three", recs.get(2).value);

        String text = NdefDecode.describe(recs);
        assertTrue(text.startsWith("1. 文字 [zh] one"));
        assertTrue(text.contains("\n2. 網址 https://x.y/z"));
        assertTrue(text.contains("\n3. 文字 [zh] three"));
    }

    @Test
    public void longRecordDecodes() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 300; i++) sb.append('A');
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(
                new NdefItem(NdefItem.TYPE_TEXT, sb.toString())));
        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        assertEquals(300, recs.get(0).value.length());
    }

    @Test
    public void utf16TextRecord() {
        // 手動組一筆 UTF-16 text 記錄：header 0xD1 (MB|ME|SR|TNF1), type 'T', payload = status 0x82 (UTF-16 + lang len 2) + "en" + UTF-16 "hi"
        byte[] text = "hi".getBytes(StandardCharsets.UTF_16);
        byte[] payload = new byte[1 + 2 + text.length];
        payload[0] = (byte) 0x82;
        payload[1] = 'e';
        payload[2] = 'n';
        System.arraycopy(text, 0, payload, 3, text.length);
        byte[] msg = new byte[4 + payload.length];
        msg[0] = (byte) 0xD1;
        msg[1] = 1;
        msg[2] = (byte) payload.length;
        msg[3] = 'T';
        System.arraycopy(payload, 0, msg, 4, payload.length);

        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        assertEquals(NdefDecode.KIND_TEXT, recs.get(0).kind);
        assertEquals("en", recs.get(0).lang);
        assertEquals("hi", recs.get(0).value);
    }

    @Test
    public void otherTnfShowsHex() {
        // TNF 4 (external) type "ab" payload {0x01, 0x02}
        byte[] msg = new byte[]{0x54, 0x02, 0x02, 'a', 'b', 0x01, 0x02};
        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        NdefDecode.Record r = recs.get(0);
        assertEquals(NdefDecode.KIND_OTHER, r.kind);
        assertEquals(4, r.tnf);
        assertEquals("ab", r.type);
        assertEquals("0102", r.value);
        assertEquals("0102", r.rawHex);
        assertTrue(NdefDecode.describe(recs).contains("其他 TNF=4 type=ab 0102"));
    }

    @Test
    public void unknownUriPrefixFallsBackToRaw() {
        // U 記錄、prefix index 250（超出前綴表）
        byte[] msg = new byte[]{0x51, 0x01, 0x03, 'U', (byte) 250, 'x', 'y'};
        List<NdefDecode.Record> recs = NdefDecode.decode(msg);
        assertEquals(1, recs.size());
        assertEquals(NdefDecode.KIND_URI, recs.get(0).kind);
        assertEquals("xy", recs.get(0).value);
    }

    @Test
    public void malformedInputNeverThrows() {
        assertEquals(0, NdefDecode.decode(null).size());
        assertEquals(0, NdefDecode.decode(new byte[0]).size());
        assertEquals(0, NdefDecode.decode(new byte[]{0x01}).size());
        // 截斷：宣告 payload 10 bytes 但只有 2 bytes
        assertEquals(0, NdefDecode.decode(new byte[]{(byte) 0xD1, 0x01, 0x0A, 'T', 0x02, 'z', 'h'}).size());
        // 4-byte 長度爆掉（0x7FFFFFFF）
        byte[] huge = new byte[]{(byte) 0xC1, 0x01, 0x7F, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 'T'};
        assertEquals(0, NdefDecode.decode(huge).size());
        // 負長度（0x80000000）
        byte[] neg = new byte[]{(byte) 0xC1, 0x01, (byte) 0x80, 0x00, 0x00, 0x00, 'T'};
        assertEquals(0, NdefDecode.decode(neg).size());
        // typeLen 大於剩下資料
        assertEquals(0, NdefDecode.decode(new byte[]{(byte) 0xD1, (byte) 0xFF, 0x00, 'T'}).size());
        // 隨機位元組
        byte[] junk = new byte[64];
        for (int i = 0; i < junk.length; i++) junk[i] = (byte) (i * 37 + 11);
        assertNotNull(NdefDecode.decode(junk));
        // 空記錄
        assertEquals(0, NdefDecode.decode(new byte[]{(byte) 0xD0, 0x00, 0x00}).size());
    }

    @Test
    public void truncatedSecondRecordKeepsFirst() {
        byte[] first = NdefCodec.encodeRecord(new NdefItem(NdefItem.TYPE_TEXT, "one"), true, false);
        byte[] second = NdefCodec.encodeRecord(new NdefItem(NdefItem.TYPE_TEXT, "two"), false, true);
        byte[] full = new byte[first.length + second.length];
        System.arraycopy(first, 0, full, 0, first.length);
        System.arraycopy(second, 0, full, first.length, second.length);
        // 砍掉第二筆一半
        byte[] cut = Arrays.copyOf(full, first.length + 2);
        List<NdefDecode.Record> recs = NdefDecode.decode(cut);
        assertEquals(1, recs.size());
        assertEquals("one", recs.get(0).value);
    }

    @Test
    public void describeEmpty() {
        assertEquals("（無 NDEF 記錄）", NdefDecode.describe(null));
        assertEquals("（無 NDEF 記錄）", NdefDecode.describe(new ArrayList<>()));
    }

    @Test
    public void uriPrefixHelpers() {
        assertEquals("", NdefCodec.uriPrefixAt(0));
        assertEquals("https://", NdefCodec.uriPrefixAt(4));
        assertEquals("tel:", NdefCodec.uriPrefixAt(5));
        assertEquals("", NdefCodec.uriPrefixAt(999));
        assertEquals("", NdefCodec.uriPrefixAt(-1));
        assertEquals(4, NdefCodec.bestUriPrefix("https://example.com"));
        assertEquals(5, NdefCodec.bestUriPrefix("tel:0912"));
        assertEquals(0, NdefCodec.bestUriPrefix("unknown:xxx"));
        assertEquals(0, NdefCodec.bestUriPrefix(null));
        assertTrue(NdefCodec.uriPrefixCount() > 30);
    }
}
