package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** NDEF 記錄編碼／解碼（NdefCodec / NdefItem）單元測試 */
public class NdefCodecTest {

    @Test
    public void textRecordRoundTrip() {
        NdefItem it = new NdefItem(NdefItem.TYPE_TEXT, "哈囉 HeliRFID");
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(it));
        assertTrue(msg.length > 0);
        // header: MB(0x80) | ME(0x40) | SR(0x10) | TNF_WELL_KNOWN(1) = 0xD1
        assertEquals((byte) 0xD1, msg[0]);
        assertEquals(1, msg[1]);           // type length
        assertEquals('T', msg[3]);         // type
        assertEquals(0x02, msg[4]);        // UTF-8 + lang len 2
        assertEquals('z', msg[5]);
        assertEquals('h', msg[6]);

        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals(1, out.size());
        assertEquals(NdefItem.TYPE_TEXT, out.get(0).type);
        assertEquals("哈囉 HeliRFID", out.get(0).value);
    }

    @Test
    public void urlRecordUsesUriPrefixTable() {
        NdefItem it = new NdefItem(NdefItem.TYPE_URL, "https://example.com/a");
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(it));
        assertEquals('U', msg[3]);
        assertEquals(0x04, msg[4]);        // "https://" prefix
        String rest = new String(msg, 5, msg.length - 5, StandardCharsets.UTF_8);
        assertEquals("example.com/a", rest);

        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals(1, out.size());
        assertEquals(NdefItem.TYPE_URL, out.get(0).type);
        assertEquals("https://example.com/a", out.get(0).value);
    }

    @Test
    public void urlWithoutSchemeGetsHttps() {
        NdefItem it = new NdefItem(NdefItem.TYPE_URL, "helirfid.example");
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(it));
        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals("https://helirfid.example", out.get(0).value);
    }

    @Test
    public void phoneAndSmsRoundTrip() {
        List<NdefItem> items = new ArrayList<>();
        items.add(new NdefItem(NdefItem.TYPE_PHONE, "0912345678"));
        items.add(new NdefItem(NdefItem.TYPE_SMS, "0912345678|你好"));

        byte[] msg = NdefCodec.encodeMessage(items);
        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals(2, out.size());
        assertEquals(NdefItem.TYPE_PHONE, out.get(0).type);
        assertEquals("0912345678", out.get(0).value);
        assertEquals(NdefItem.TYPE_SMS, out.get(1).type);
        assertEquals("0912345678|你好", out.get(1).value);
    }

    @Test
    public void multiRecordFlagsMbMe() {
        List<NdefItem> items = new ArrayList<>();
        items.add(new NdefItem(NdefItem.TYPE_TEXT, "one"));
        items.add(new NdefItem(NdefItem.TYPE_URL, "http://a.b"));
        items.add(new NdefItem(NdefItem.TYPE_TEXT, "three"));

        byte[] msg = NdefCodec.encodeMessage(items);
        // 第一筆：MB 有設、ME 沒設、SR 有設、TNF=1 → 0x91
        assertEquals((byte) 0x91, msg[0]);

        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals(3, out.size());
        assertEquals("one", out.get(0).value);
        assertEquals("http://a.b", out.get(1).value);
        assertEquals("three", out.get(2).value);
    }

    @Test
    public void longRecordUsesFourByteLength() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 300; i++) sb.append('A');
        NdefItem it = new NdefItem(NdefItem.TYPE_TEXT, sb.toString());
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(it));
        // SR 位元應為 0（payload >= 256）
        assertEquals(0, msg[0] & 0x10);
        List<NdefItem> out = NdefCodec.decodeMessage(msg);
        assertEquals(1, out.size());
        assertEquals(300, out.get(0).value.length());
    }

    @Test
    public void emptyInputs() {
        assertEquals(0, NdefCodec.encodeMessage(null).length);
        assertEquals(0, NdefCodec.encodeMessage(new ArrayList<>()).length);
        assertEquals(0, NdefCodec.decodeMessage(null).size());
        assertEquals(0, NdefCodec.decodeMessage(new byte[0]).size());
    }

    @Test
    public void prefsStringRoundTrip() {
        List<NdefItem> items = new ArrayList<>();
        items.add(new NdefItem(NdefItem.TYPE_TEXT, "第一行\n第二行"));
        items.add(new NdefItem(NdefItem.TYPE_URL, "https://x.y/z?a=1&b=2"));
        items.add(new NdefItem(NdefItem.TYPE_PHONE, "0912345678"));
        items.add(new NdefItem(NdefItem.TYPE_SMS, "0912345678|hi\tthere"));

        String pref = NdefCodec.itemsToPref(items);
        List<NdefItem> out = NdefCodec.prefToItems(pref);
        assertEquals(4, out.size());
        assertEquals(NdefItem.TYPE_TEXT, out.get(0).type);
        assertEquals("第一行\n第二行", out.get(0).value);
        assertEquals("https://x.y/z?a=1&b=2", out.get(1).value);
        assertEquals(NdefItem.TYPE_PHONE, out.get(2).type);
        assertEquals("0912345678|hi\tthere", out.get(3).value);
    }

    @Test
    public void prefsIgnoresBadLines() {
        assertEquals(0, NdefCodec.prefToItems(null).size());
        assertEquals(0, NdefCodec.prefToItems("").size());
        assertEquals(0, NdefCodec.prefToItems("garbage\n123\t\n").size());
    }

    @Test
    public void ndefBytesMatchNfcApiShape() {
        // 確認電話記錄的 URI 前綴是 0x05 (tel:)
        byte[] msg = NdefCodec.encodeMessage(Arrays.asList(new NdefItem(NdefItem.TYPE_PHONE, "123")));
        assertEquals('U', msg[3]);
        assertEquals(0x05, msg[4]);
        assertArrayEquals("123".getBytes(StandardCharsets.UTF_8), Arrays.copyOfRange(msg, 5, msg.length));
    }
}
