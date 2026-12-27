package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** ApduScript（自訂 AID / APDU 腳本比對）單元測試 */
public class ApduScriptTest {

    private static final String SCRIPT =
            "# 自訂 APDU 腳本\n"
                    + "00A4040007A0000002471001=6F0A9000\n"
                    + "00A40400=9000\n"
                    + "00CA9F7F=9F7F029000\n"
                    + "\n"
                    + "garbage line\n"
                    + "00B0=1234\n";

    @Test
    public void parseCountsValidLines() {
        ApduScript s = ApduScript.parse(SCRIPT);
        assertEquals(4, s.size());
    }

    @Test
    public void prefixMatchLongestWins() {
        ApduScript s = ApduScript.parse(SCRIPT);
        // 完整 SELECT AID → 命中較長的前綴
        assertEquals("6F0A9000", s.matchHex("00A4040007A0000002471001"));
        // 只到 00A40400 → 命中較短規則
        assertEquals("9000", s.matchHex("00A4040002ABCD"));
    }

    @Test
    public void noMatchReturnsNull() {
        ApduScript s = ApduScript.parse(SCRIPT);
        assertNull(s.matchHex("00C00000"));
        assertNull(s.match(new byte[]{0x00, (byte) 0xC0, 0x00, 0x00}));
        assertNull(s.matchHex("80CA9F7F00"));
    }

    @Test
    public void matchBytes() {
        ApduScript s = ApduScript.parse(SCRIPT);
        byte[] apdu = ApduScript.hexToBytes("00B0");
        assertArrayEquals(new byte[]{0x12, 0x34}, s.match(apdu));
    }

    @Test
    public void emptyAndNullScripts() {
        assertEquals(0, ApduScript.parse(null).size());
        assertEquals(0, ApduScript.parse("").size());
        assertNull(ApduScript.parse("").matchHex("00A40400"));
        assertNull(ApduScript.parse(SCRIPT).match(null));
    }

    @Test
    public void hexHelpers() {
        byte[] b = ApduScript.hexToBytes("00 a4 04 00");
        assertArrayEquals(new byte[]{0x00, (byte) 0xA4, 0x04, 0x00}, b);
        assertEquals("00A40400", ApduScript.bytesToHex(b));
        assertEquals(0, ApduScript.hexToBytes("xyz").length);
        assertEquals(0, ApduScript.hexToBytes("123").length);   // 奇數長度
    }

    @Test
    public void responseCanBeEmpty() {
        ApduScript s = ApduScript.parse("00A4=\n");
        assertEquals(1, s.size());
        assertEquals("", s.matchHex("00A40400"));
        assertEquals(0, s.match(ApduScript.hexToBytes("00A40400")).length);
    }
}
