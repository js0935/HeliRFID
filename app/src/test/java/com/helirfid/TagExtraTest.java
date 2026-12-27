package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** TagExtra（Ultralight / NTAG 卡型判斷、page 格式化）單元測試 */
public class TagExtraTest {

    @Test
    public void ultralightFourByteUid() {
        // ATQA 0400（bytes 04 00）＋ SAK 00 ＋ type=TYPE_ULTRALIGHT(1) ＋ UID 4 bytes
        assertEquals("MIFARE Ultralight",
                TagExtra.ultralightKind(TagExtra.ATQA_UL_4BYTE, 0x00, TagExtra.UL_TYPE_ULTRALIGHT, 4));
        assertEquals(16, TagExtra.guessPageCount(TagExtra.ATQA_UL_4BYTE, 0x00,
                TagExtra.UL_TYPE_ULTRALIGHT, 4));
    }

    @Test
    public void ntagSevenByteUid() {
        // NTAG21x：ATQA 4400、SAK 00、UID 7 bytes；Android 會回 TYPE_ULTRALIGHT
        String kind = TagExtra.ultralightKind(TagExtra.ATQA_UL_7BYTE, 0x00,
                TagExtra.UL_TYPE_ULTRALIGHT, 7);
        assertTrue(kind.contains("NTAG"));
        assertEquals(45, TagExtra.guessPageCount(TagExtra.ATQA_UL_7BYTE, 0x00,
                TagExtra.UL_TYPE_ULTRALIGHT, 7));
    }

    @Test
    public void ultralightC() {
        assertEquals("MIFARE Ultralight C",
                TagExtra.ultralightKind(TagExtra.ATQA_UL_7BYTE, 0x00, TagExtra.UL_TYPE_ULTRALIGHT_C, 7));
        assertEquals(48, TagExtra.guessPageCount(TagExtra.ATQA_UL_7BYTE, 0x00,
                TagExtra.UL_TYPE_ULTRALIGHT_C, 7));
    }

    @Test
    public void unknownTypeFallsBackToAtqaSak() {
        assertTrue(TagExtra.ultralightKind(TagExtra.ATQA_UL_7BYTE, 0x00,
                TagExtra.UL_TYPE_UNKNOWN, 7).contains("可能是 NTAG"));
        assertTrue(TagExtra.ultralightKind(TagExtra.ATQA_UL_4BYTE, 0x00,
                TagExtra.UL_TYPE_UNKNOWN, 4).contains("可能是 MIFARE Ultralight"));
        assertEquals(16, TagExtra.guessPageCount(TagExtra.ATQA_UL_4BYTE, 0x00,
                TagExtra.UL_TYPE_UNKNOWN, 4));
        assertEquals(45, TagExtra.guessPageCount(TagExtra.ATQA_UL_7BYTE, 0x00,
                TagExtra.UL_TYPE_UNKNOWN, 7));
    }

    @Test
    public void nonUltralight() {
        // Classic 1K：ATQA 0400? Classic 1K 是 0004（bytes 04 00）但 SAK=08 → 非 Ultralight
        assertEquals("非 Ultralight",
                TagExtra.ultralightKind(TagExtra.ATQA_UL_4BYTE, 0x08, TagExtra.UL_TYPE_UNKNOWN, 4));
        assertEquals(0, TagExtra.guessPageCount(TagExtra.ATQA_UL_4BYTE, 0x08,
                TagExtra.UL_TYPE_UNKNOWN, 4));
        assertEquals("非 Ultralight", TagExtra.ultralightKind(0x0000, 0x20, 0, 7));
    }

    @Test
    public void formatPages() {
        byte[] data = new byte[]{
                0x04, (byte) 0xA1, (byte) 0xB2, (byte) 0xC3,
                0x11, 0x22, 0x33, 0x44,
                0x00, 0x00, 0x00, 0x00};
        String s = TagExtra.formatPages(data, 0);
        assertEquals("P00 : 04A1B2C3\nP01 : 11223344\nP02 : 00000000", s);

        // 起始 page 不是 0
        assertEquals("P04 : 11223344", TagExtra.formatPages(new byte[]{0x11, 0x22, 0x33, 0x44}, 4));

        // 非 4 的倍數：多餘 bytes 忽略
        assertEquals("P00 : 04A1B2C3", TagExtra.formatPages(new byte[]{0x04, (byte) 0xA1, (byte) 0xB2, (byte) 0xC3, 0x7F}, 0));

        assertEquals("", TagExtra.formatPages(null, 0));
        assertEquals("", TagExtra.formatPages(new byte[0], 0));
    }

    @Test
    public void atqaInt() {
        assertEquals(0x0400, TagExtra.atqaInt(new byte[]{0x04, 0x00}));
        assertEquals(0x4400, TagExtra.atqaInt(new byte[]{0x44, 0x00}));
        assertEquals(0x0000, TagExtra.atqaInt(null));
        assertEquals(0x0000, TagExtra.atqaInt(new byte[]{0x04}));
    }
}
