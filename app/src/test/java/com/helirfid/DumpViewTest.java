package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** DumpView（block hex/ascii、value block、access bits、trailer、編輯）單元測試 */
public class DumpViewTest {

    private static byte[] dump1024() {
        return new byte[64 * 16];
    }

    /** 在 dump 的指定 trailer block 寫入 keyA / access / gpb / keyB */
    private static void setTrailer(byte[] dump, int sector, String keyA, int b6, int b7, int b8, String keyB) {
        int off = DumpView.sectorTrailerBlock(sector) * 16;
        byte[] ka = NfcUid.fromHex(keyA);
        System.arraycopy(ka, 0, dump, off, 6);
        dump[off + 6] = (byte) b6;
        dump[off + 7] = (byte) b7;
        dump[off + 8] = (byte) b8;
        dump[off + 9] = (byte) 0x69;   // GPB
        byte[] kb = NfcUid.fromHex(keyB);
        System.arraycopy(kb, 0, dump, off + 10, 6);
    }

    @Test
    public void blockHexAndAscii() {
        byte[] dump = dump1024();
        String hex = "48454C4C4F000102030405060708090A";
        assertTrue(DumpView.setBlockHex(dump, 5, hex));
        assertEquals(hex, DumpView.blockHex(dump, 5));
        assertEquals("HELLO...........", DumpView.blockAscii(dump, 5));
        assertEquals("", DumpView.blockHex(dump, 999));
    }

    @Test
    public void setBlockHexValidates() {
        byte[] dump = dump1024();
        assertFalse(DumpView.setBlockHex(dump, 0, "1234"));                       // 太短
        assertFalse(DumpView.setBlockHex(dump, 0, "ZZ".repeat(16)));              // 非 hex
        assertFalse(DumpView.setBlockHex(dump, -1, "00".repeat(16)));             // 負 block
        assertFalse(DumpView.setBlockHex(dump, 64, "00".repeat(16)));             // 超出範圍
        assertFalse(DumpView.setBlockHex(null, 0, "00".repeat(16)));
        assertTrue(DumpView.setBlockHex(dump, 63, "00".repeat(16)));
        assertTrue(DumpView.setBlockHex(dump, 0, "aa bb cc dd ee ff 00 11 22 33 44 55 66 77 88 99")); // 容許空白
        assertEquals("AABBCCDDEEFF00112233445566778899", DumpView.blockHex(dump, 0));
    }

    @Test
    public void valueBlockDecode() {
        // value = 1234 (0x04D2) little-endian
        byte[] b = new byte[16];
        int v = 1234;
        int nv = ~v;
        b[0] = (byte) (v & 0xFF); b[1] = (byte) ((v >>> 8) & 0xFF);
        b[2] = (byte) ((v >>> 16) & 0xFF); b[3] = (byte) ((v >>> 24) & 0xFF);
        b[4] = (byte) (nv & 0xFF); b[5] = (byte) ((nv >>> 8) & 0xFF);
        b[6] = (byte) ((nv >>> 16) & 0xFF); b[7] = (byte) ((nv >>> 24) & 0xFF);
        b[8] = b[0]; b[9] = b[1]; b[10] = b[2]; b[11] = b[3];
        int addr = 5;
        b[12] = (byte) addr; b[13] = (byte) (~addr & 0xFF); b[14] = (byte) addr; b[15] = (byte) (~addr & 0xFF);

        DumpView.ValueBlock vb = DumpView.decodeValueBlock(b);
        assertTrue(vb.valid);
        assertEquals(1234, vb.value);
        assertEquals(5, vb.addr);

        // 改壞一個 byte → 應判定不合法
        b[5] ^= 0x01;
        DumpView.ValueBlock bad = DumpView.decodeValueBlock(b);
        assertFalse(bad.valid);
    }

    @Test
    public void transportConfigAccessBits() {
        // 工廠預設：FF 07 80（資料 block 000、trailer 001）
        byte[] dump = dump1024();
        setTrailer(dump, 0, "FFFFFFFFFFFF", 0xFF, 0x07, 0x80, "FFFFFFFFFFFF");
        DumpView.Trailer t = DumpView.decodeTrailer(dump, 0);
        assertEquals("FFFFFFFFFFFF", t.keyA);
        assertEquals("FFFFFFFFFFFF", t.keyB);
        assertEquals("FF0780", t.accessHex);
        assertEquals(0x69, t.gpb);
        assertTrue(t.bitsValid);
        for (int i = 0; i < 3; i++) {
            assertEquals(0, t.access[i].c1);
            assertEquals(0, t.access[i].c2);
            assertEquals(0, t.access[i].c3);
            assertTrue(t.dataPerm[i].contains("讀 AB"));
            assertTrue(t.dataPerm[i].contains("寫 AB"));
        }
        // trailer 001
        assertEquals(0, t.access[3].c1);
        assertEquals(0, t.access[3].c2);
        assertEquals(1, t.access[3].c3);
        assertTrue(t.trailerPerm.contains("KeyA: 寫 不可"));
        assertTrue(t.trailerPerm.contains("KeyB: 讀 AB·寫 B"));
    }

    @Test
    public void accessBits7F0788() {
        byte[] dump = dump1024();
        setTrailer(dump, 1, "A0A1A2A3A4A5", 0x7F, 0x07, 0x88, "D3F7D3F7D3F7");
        DumpView.Trailer t = DumpView.decodeTrailer(dump, 1);
        assertTrue(t.bitsValid);
        for (int i = 0; i < 3; i++) {
            assertEquals(0, t.access[i].c1);
            assertEquals(0, t.access[i].c2);
            assertEquals(0, t.access[i].c3);
        }
        // trailer: 011
        assertEquals(0, t.access[3].c1);
        assertEquals(1, t.access[3].c2);
        assertEquals(1, t.access[3].c3);
        assertTrue(t.trailerPerm.contains("KeyA: 寫 B"));
    }

    @Test
    public void accessBitsInvalidComplement() {
        byte[] dump = dump1024();
        setTrailer(dump, 2, "FFFFFFFFFFFF", 0x00, 0x00, 0x00, "FFFFFFFFFFFF");
        DumpView.Trailer t = DumpView.decodeTrailer(dump, 2);
        assertFalse(t.bitsValid);
        assertFalse(t.access[0].valid);
    }

    @Test
    public void dataBlockPermissionsTable() {
        assertEquals("讀 AB / 寫 AB / 加值 AB / 減值·轉移·還原 AB", DumpView.dataBlockPerm(0, 0, 0));
        assertTrue(DumpView.dataBlockPerm(0, 1, 0).contains("寫 不可"));
        assertTrue(DumpView.dataBlockPerm(1, 0, 0).contains("寫 B"));
        assertTrue(DumpView.dataBlockPerm(0, 1, 1).contains("讀 B"));
        assertTrue(DumpView.dataBlockPerm(1, 1, 1).contains("讀 不可"));
    }

    @Test
    public void describeSectorContainsAll() {
        byte[] dump = dump1024();
        setTrailer(dump, 0, "FFFFFFFFFFFF", 0xFF, 0x07, 0x80, "FFFFFFFFFFFF");
        DumpView.setBlockHex(dump, 0, "11223344556677889900AABBCCDDEEFF");
        String text = DumpView.describeSector(dump, 0);
        assertTrue(text.contains("扇區 0"));
        assertTrue(text.contains("Key A  FFFFFFFFFFFF"));
        assertTrue(text.contains("Key B  FFFFFFFFFFFF"));
        assertTrue(text.contains("11223344556677889900AABBCCDDEEFF"));
        assertTrue(text.contains("[trailer]"));
        assertTrue(text.contains("Access FF0780"));
    }

    @Test
    public void sectorLayout() {
        assertEquals(0, DumpView.sectorFirstBlock(0));
        assertEquals(3, DumpView.sectorTrailerBlock(0));
        assertEquals(4, DumpView.sectorBlockCount(0));
        assertEquals(15, DumpView.sectorTrailerBlock(3));
        assertEquals(16, DumpView.sectorBlockCount(32));
        assertEquals(128, DumpView.sectorFirstBlock(32));
        assertEquals(143, DumpView.sectorTrailerBlock(32));
    }
}
