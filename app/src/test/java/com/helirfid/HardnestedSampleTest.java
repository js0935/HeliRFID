package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** HardnestedSample（方向 E 第一階段：資料層）單元測試 */
public class HardnestedSampleTest {

    private static final String GOOD =
            "# HeliRFID hardnested sample v1\n"
                    + "uid=A0B1C2D3\n"
                    + "sector=1\n"
                    + "block=7\n"
                    + "auth=11223344:55667788:FF\n"
                    + "auth=11223344:99AABBCC:0F|第二筆\n"
                    + "// 這是註解\n"
                    + "\n"
                    + "source=PN532\n";

    private static String expectIae(String text, String mustContain) {
        try {
            HardnestedSample.parse(text);
            fail("應該丟例外：" + text);
            return null;
        } catch (IllegalArgumentException e) {
            assertTrue("訊息應含「" + mustContain + "」，實際：" + e.getMessage(),
                    e.getMessage() != null && e.getMessage().contains(mustContain));
            return e.getMessage();
        }
    }

    @Test
    public void parseGoodSample() {
        HardnestedSample s = HardnestedSample.parse(GOOD);
        assertEquals("A0B1C2D3", s.uid);
        assertEquals(1, s.sector);
        assertEquals(7, s.block);
        assertEquals("PN532", s.source);
        assertEquals(2, s.auths.size());

        HardnestedSample.Auth a0 = s.auths.get(0);
        assertEquals(0x11223344, a0.nt);
        assertEquals(0x55667788, a0.ntEnc);
        assertEquals(0xFF, a0.par);
        assertEquals("", a0.note);

        HardnestedSample.Auth a1 = s.auths.get(1);
        assertEquals(0x99AABBCC, a1.ntEnc);
        assertEquals(0x0F, a1.par);
        assertEquals("第二筆", a1.note);
    }

    @Test
    public void roundTripKeepsEverything() {
        HardnestedSample s = HardnestedSample.parse(GOOD);
        String out = s.serialize();
        assertTrue(out.startsWith(HardnestedSample.MAGIC));

        HardnestedSample back = HardnestedSample.parse(out);
        assertEquals(s.uid, back.uid);
        assertEquals(s.sector, back.sector);
        assertEquals(s.block, back.block);
        assertEquals(s.source, back.source);
        assertEquals(s.auths.size(), back.auths.size());
        for (int i = 0; i < s.auths.size(); i++) {
            HardnestedSample.Auth a = s.auths.get(i);
            HardnestedSample.Auth b = back.auths.get(i);
            assertEquals(a.nt, b.nt);
            assertEquals(a.ntEnc, b.ntEnc);
            assertEquals(a.par, b.par);
            assertEquals(a.note, b.note);
        }
        // 再序列化一次內容完全相同
        assertEquals(out, back.serialize());
    }

    @Test
    public void emptyAuthListAllowed() {
        HardnestedSample s = HardnestedSample.parse("uid=A0B1C2D3\nsector=0\n");
        assertEquals(0, s.auths.size());
        HardnestedSample.Stats st = s.stats();
        assertEquals(0, st.count);
        assertEquals(0, st.distinctNt);
        assertEquals(0, st.parityOnes);
        assertEquals(0, st.parityZeros);
        // block 沒給 → sector*4+3
        assertEquals(3, s.block);
        // 空字串（無 uid）→ 例外
        expectIae("", "缺少 uid");
        expectIae(null, "樣本內容為空");
    }

    @Test
    public void defaultBlockIsSectorTrailer() {
        HardnestedSample s = HardnestedSample.parse("uid=A0B1C2D3\nsector=5\n");
        assertEquals(5 * 4 + 3, s.block);
        HardnestedSample s2 = HardnestedSample.parse("uid=A0B1C2D3\nsector=5\nblock=19\n");
        assertEquals(19, s2.block);
    }

    @Test
    public void badAuthLengths() {
        expectIae("uid=A0B1C2D3\nauth=112233:55667788:FF\n", "nt 需 4 bytes");
        expectIae("uid=A0B1C2D3\nauth=11223344:5566:FF\n", "ntEnc 需 4 bytes");
        expectIae("uid=A0B1C2D3\nauth=11223344:55667788:F\n", "par 需 1 byte");
        expectIae("uid=A0B1C2D3\nauth=11223344:55667788:FFFF\n", "par 需 1 byte");
        expectIae("uid=A0B1C2D3\nauth=1122334455667788FF\n", "3 段");
    }

    @Test
    public void badNonHex() {
        expectIae("uid=A0B1C2D3\nauth=11223344:5566778G:FF\n", "非 hex");
        expectIae("uid=A0B1C2D3\nauth=ZZZZZZZZ:55667788:FF\n", "非 hex");
        expectIae("uid=A0B1C2D3\nauth=11223344:55667788:XY\n", "非 hex");
        expectIae("uid=GGGGGGGG\n", "非 hex");
    }

    @Test
    public void badUid() {
        expectIae("uid=A0B1C2\n", "uid 格式錯誤");                 // 3 bytes 太短
        expectIae("uid=A0B1C2D3E4F5A6B7C8\n", "uid 格式錯誤");     // 9 bytes 太長
        expectIae("uid=\n", "uid 不可為空");
        expectIae("sector=0\n", "缺少 uid");
        // 4 bytes 與 7 bytes 都合法
        assertEquals("A0B1C2D3", HardnestedSample.parse("uid=A0B1C2D3\n").uid);
        assertEquals("04A1B2C3D4E5F6", HardnestedSample.parse("uid=04A1B2C3D4E5F6\n").uid);
        // 小寫自動轉大寫
        assertEquals("A0B1C2D3", HardnestedSample.parse("uid=a0b1c2d3\n").uid);
        // 空白分隔也可
        assertEquals("A0B1C2D3", HardnestedSample.parse("uid=A0 B1 C2 D3\n").uid);
    }

    @Test
    public void badSectorAndBlock() {
        expectIae("uid=A0B1C2D3\nsector=abc\n", "不是整數");
        expectIae("uid=A0B1C2D3\nsector=-1\n", "sector 不可為負");
        expectIae("uid=A0B1C2D3\nblock=-5\n", "block 不可為負");
        expectIae("uid=A0B1C2D3\n這行沒有等號\n", "無法解析行");
    }

    @Test
    public void ignoresUnknownFieldsAndComments() {
        HardnestedSample s = HardnestedSample.parse(
                "# comment\n// another\nfoo=bar\nuid=A0B1C2D3\nweird=123\nauth=11223344:55667788:FF\n");
        assertEquals("A0B1C2D3", s.uid);
        assertEquals(1, s.auths.size());
    }

    @Test
    public void statsAreCorrect() {
        HardnestedSample s = HardnestedSample.parse(
                "uid=A0B1C2D3\n"
                        + "auth=00000001:11111111:F0\n"    // 11110000 → 4 ones
                        + "auth=00000002:22222222:00\n"    // 00000000 → 0 ones
                        + "auth=00000001:33333333:FF\n");  // 11111111 → 8 ones（nt 重複）

        HardnestedSample.Stats st = s.stats();
        assertEquals(3, st.count);
        assertEquals(2, st.distinctNt);         // nt 1 重複 → 只有 1、2 兩個
        assertEquals(12, st.parityOnes);
        assertEquals(24 - 12, st.parityZeros);
        // 每 bit 位置：F0 的 1 在前 4 個 bit，FF 全 1 → 位置 0..3 各 2，位置 4..7 各 1
        assertArrayEquals(new int[]{2, 2, 2, 2, 1, 1, 1, 1}, st.parityOnesPerBit);
        assertTrue(s.summary().contains("樣本 3 筆（不同 nt 2 個）"));
        assertTrue(s.summary().contains("12/12"));
    }

    @Test
    public void statsOnEmptyAndSingle() {
        HardnestedSample empty = HardnestedSample.parse("uid=A0B1C2D3\n");
        assertEquals(0, empty.stats().count);
        assertEquals(0, empty.stats().distinctNt);

        HardnestedSample one = HardnestedSample.parse("uid=A0B1C2D3\nauth=11223344:55667788:01\n");
        HardnestedSample.Stats st = one.stats();
        assertEquals(1, st.count);
        assertEquals(1, st.distinctNt);
        assertEquals(1, st.parityOnes);
        assertEquals(7, st.parityZeros);
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 0, 1}, st.parityOnesPerBit);
    }

    @Test
    public void authHelpers() {
        HardnestedSample.Auth a = new HardnestedSample.Auth(0x11223344, 0x99AABBCC, 0x81);
        assertArrayEquals(new byte[]{0x11, 0x22, 0x33, 0x44}, a.ntBytes());
        assertArrayEquals(new byte[]{(byte) 0x99, (byte) 0xAA, (byte) 0xBB, (byte) 0xCC}, a.ntEncBytes());
        assertEquals(1, a.parBit(0));     // bit7
        assertEquals(0, a.parBit(1));
        assertEquals(1, a.parBit(7));     // bit0
        assertEquals("10000001", a.parString());
        assertEquals("11223344:99AABBCC:81", a.key());
        assertEquals("11223344:99AABBCC:81", a.toString());

        a.note = "hello";
        assertEquals("11223344:99AABBCC:81|hello", a.toString());

        assertEquals(0x11223344, HardnestedSample.bytesToInt(new byte[]{0x11, 0x22, 0x33, 0x44}, 0));
        assertArrayEquals(new byte[]{0x11, 0x22, 0x33, 0x44},
                HardnestedSample.intToBytes(0x11223344));
        assertEquals(1, HardnestedSample.parityBit(0x80, 0));
        assertEquals(0, HardnestedSample.parityBit(0x80, 7));

        try {
            a.parBit(8);
            fail("parBit(8) 應丟例外");
        } catch (IllegalArgumentException ignored) {
        }
        try {
            HardnestedSample.bytesToInt(new byte[3], 0);
            fail("bytesToInt 長度不足應丟例外");
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Test
    public void sampleCountLimit() {
        StringBuilder sb = new StringBuilder("uid=A0B1C2D3\n");
        for (int i = 0; i < HardnestedSample.MAX_SAMPLES; i++) {
            sb.append(String.format("auth=%08X:00000000:00\n", i));
        }
        HardnestedSample ok = HardnestedSample.parse(sb.toString());
        assertEquals(HardnestedSample.MAX_SAMPLES, ok.auths.size());
        assertEquals(HardnestedSample.MAX_SAMPLES, ok.stats().distinctNt);

        // 多一筆就爆
        sb.append("auth=00000000:00000000:00\n");
        expectIae(sb.toString(), "超過上限");
    }

    @Test
    public void serializeEmptyIsStillParsable() {
        HardnestedSample s = HardnestedSample.parse("uid=A0B1C2D3\nsector=0\n");
        String out = s.serialize();
        assertFalse(out.contains("auth="));
        HardnestedSample back = HardnestedSample.parse(out);
        assertEquals("A0B1C2D3", back.uid);
        assertEquals(0, back.auths.size());
        assertNotNull(back.stats());
    }
}
