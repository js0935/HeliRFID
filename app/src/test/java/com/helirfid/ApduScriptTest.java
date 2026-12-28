package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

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

    // ── 方向 AA：行內註解 ──────────────────────────────

    @Test
    public void hashInlineCommentNotIncludedInResponse() {
        ApduScript s = ApduScript.parse("00A4=9000 # select\n00CA=9F7F029000#get data\n");
        assertEquals(2, s.size());
        assertEquals("9000", s.matchHex("00A40400"));
        assertEquals("9F7F029000", s.matchHex("00CA9F7F00"));
        assertEquals("9000", s.entries().get(0).responseHex);
        assertEquals("00A4", s.entries().get(0).prefixHex);
    }

    @Test
    public void slashInlineCommentNotIncludedInResponse() {
        ApduScript s = ApduScript.parse("00A4=9000 // select\n00CA9F7F=9F7F029000//get data\n");
        assertEquals(2, s.size());
        assertEquals("9000", s.matchHex("00A40400"));
        assertEquals("9F7F029000", s.matchHex("00CA9F7F00"));
        // 混合註解：# 與 // 取最前面出現的
        ApduScript mixed = ApduScript.parse("00A4=9000 // a # b\n00B0=1234 # c // d\n");
        assertEquals(2, mixed.size());
        assertEquals("9000", mixed.matchHex("00A40400"));
        assertEquals("1234", mixed.matchHex("00B00000"));
    }

    // ── 方向 AA：Entry.line ────────────────────────────

    @Test
    public void parseEntryLineNumbersPreserveOriginalLines() {
        String script = "# 註解\n"
                + "\n"
                + "// 另一種註解\n"
                + "00A4=9000 # inline\n"
                + "bad line\n"
                + "00B0 = 12:34 // inline\n"
                + "00C0=00\n";
        ApduScript s = ApduScript.parse(script);
        assertEquals(3, s.size());
        assertEquals(4, s.entries().get(0).line);
        assertEquals(6, s.entries().get(1).line);
        assertEquals(7, s.entries().get(2).line);
        // 舊建構子保留，line 為 0
        ApduScript.Entry legacy = new ApduScript.Entry("00A4", "9000");
        assertEquals(0, legacy.line);
        assertEquals("00A4", legacy.prefixHex);
        assertEquals("9000", legacy.responseHex);
    }

    // ── 方向 AA：validate ──────────────────────────────

    @Test
    public void validateMissingEquals() {
        assertEquals(Collections.singletonList("第 1 行：缺少 '='"),
                ApduScript.validate("garbage line"));
        assertEquals(Collections.singletonList("第 2 行：缺少 '='"),
                ApduScript.validate("# 註解\n00A40400 9000\n"));
    }

    @Test
    public void validateEmptyPrefix() {
        assertEquals(Collections.singletonList("第 1 行：指令前綴為空"),
                ApduScript.validate("=9000"));
        assertEquals(Collections.singletonList("第 2 行：指令前綴為空"),
                ApduScript.validate("00A4=9000\n  :  = 9000\n"));
    }

    @Test
    public void validateNonHexPrefix() {
        assertEquals(Collections.singletonList("第 1 行：指令前綴含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("00A4?=9000"));
        assertEquals(Collections.singletonList("第 1 行：指令前綴含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("00/A4=9000"));
        assertEquals(Collections.singletonList("第 1 行：指令前綴含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("GG=9000"));
    }

    @Test
    public void validateOddPrefixLength() {
        assertEquals(Collections.singletonList("第 1 行：指令前綴長度需為偶數"),
                ApduScript.validate("00A=9000"));
        assertEquals(Collections.singletonList("第 1 行：指令前綴長度需為偶數"),
                ApduScript.validate("0 0 A 4 0=9000"));
    }

    @Test
    public void validateNonHexResponse() {
        assertEquals(Collections.singletonList("第 1 行：回應含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("00A4=90ZZ"));
        assertEquals(Collections.singletonList("第 1 行：回應含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("00A4=90-00"));
        assertEquals(Collections.singletonList("第 1 行：回應含非 hex 字元（只允許 hex、空白、冒號）"),
                ApduScript.validate("00A4=9000=1234"));
    }

    @Test
    public void validateOddResponseLength() {
        assertEquals(Collections.singletonList("第 1 行：回應長度需為偶數"),
                ApduScript.validate("00A4=900"));
        assertEquals(Collections.singletonList("第 1 行：回應長度需為偶數"),
                ApduScript.validate("00A4=9 0 0"));
    }

    @Test
    public void validateReportsLineNumbersAndMatchesParseCount() {
        String script = "# 標題\n"
                + "00A4=9000 # select\n"
                + "garbage line\n"
                + "\n"
                + "00B0=123\n"
                + "00B1=12:34 // ok\n"
                + "00B2=ZZ\n";
        List<String> errors = ApduScript.validate(script);
        assertEquals(Arrays.asList(
                "第 3 行：缺少 '='",
                "第 5 行：回應長度需為偶數",
                "第 7 行：回應含非 hex 字元（只允許 hex、空白、冒號）"), errors);
        // 有效行：第 2 行、第 6 行；validate 通過的行數等於 parse.size()
        ApduScript parsed = ApduScript.parse(script);
        assertEquals(2, parsed.size());
        assertEquals(2, parsed.entries().get(0).line);
        assertEquals(6, parsed.entries().get(1).line);
    }

    @Test
    public void validateValidScriptReturnsEmptyAndCountEqualsParse() {
        String script = "# 自訂腳本\n"
                + "// 第二種註解\n"
                + "00 A4 04 00 = 90:00 # select\n"
                + "\n"
                + "00 B0 = 12 34 // read\n"
                + "00C0= # 空回應\n"
                + "   # 只有註解\n";
        assertTrue(ApduScript.validate(script).isEmpty());
        assertEquals(3, ApduScript.parse(script).size());

        assertTrue(ApduScript.validate(null).isEmpty());
        assertTrue(ApduScript.validate("").isEmpty());
        assertTrue(ApduScript.validate("# 只有註解\n// 另一行\n\n   \n").isEmpty());
        assertEquals(0, ApduScript.parse("# 只有註解\n// 另一行\n\n   \n").size());
    }

    @Test
    public void strictSeparatorsAllowOnlySpacesAndColons() {
        // 空白與冒號作為分隔皆合法
        ApduScript ok = ApduScript.parse("00 A4:04 00 = 90:00\n00CA:9F7F=9F 7F:02 90 00\n");
        assertEquals(2, ok.size());
        assertEquals("00A40400", ok.entries().get(0).prefixHex);
        assertEquals("9000", ok.entries().get(0).responseHex);
        assertEquals("00CA9F7F", ok.entries().get(1).prefixHex);
        assertEquals("9F7F029000", ok.entries().get(1).responseHex);

        // 其他符號（-、_、/）不允許
        assertEquals(0, ApduScript.parse("00-A4=9000\n00_A4=9000\n00/A4=9000\n00A4=90-00\n").size());
        assertEquals(4, ApduScript.validate("00-A4=9000\n00_A4=9000\n00/A4=9000\n00A4=90-00\n").size());
    }

    // ── 方向 AA：isValidApduHex ────────────────────────

    @Test
    public void isValidApduHexCases() {
        assertTrue(ApduScript.isValidApduHex("00A40400"));
        assertTrue(ApduScript.isValidApduHex("00 a4 04 00"));
        assertTrue(ApduScript.isValidApduHex("00:a4:04:00"));
        assertTrue(ApduScript.isValidApduHex("0a"));

        assertFalse(ApduScript.isValidApduHex(null));
        assertFalse(ApduScript.isValidApduHex(""));
        assertFalse(ApduScript.isValidApduHex("   "));
        assertFalse(ApduScript.isValidApduHex("::"));
        assertFalse(ApduScript.isValidApduHex("00A"));
        assertFalse(ApduScript.isValidApduHex("00A4Z1"));
        assertFalse(ApduScript.isValidApduHex("00/A4"));
        assertFalse(ApduScript.isValidApduHex("00-A4"));
    }

    // ── 方向 AA：explainHex ────────────────────────────

    @Test
    public void explainHexHitShowsLinePrefixAndResponse() {
        ApduScript s = ApduScript.parse("# 標題\n00A40400=9000\n00A4040007A0000002471001=6F0A9000\n");
        assertEquals("命中第 3 行規則（前綴 00A4040007A0000002471001）→ 回應 6F0A9000",
                s.explainHex("00A4040007A0000002471001"));
        // 最長前綴優先
        assertEquals("命中第 2 行規則（前綴 00A40400）→ 回應 9000",
                s.explainHex("00 A4 04 00 02 AB CD"));
        // 前綴可含冒號／小寫
        assertEquals("命中第 2 行規則（前綴 00A40400）→ 回應 9000",
                s.explainHex("00:a4:04:00"));
    }

    @Test
    public void explainHexEmptyResponse() {
        ApduScript s = ApduScript.parse("00A4=\n");
        assertEquals("命中第 1 行規則（前綴 00A4）→ 回應 （空，僅回狀態字）",
                s.explainHex("00A40400"));
    }

    @Test
    public void explainHexLegacyEntryWithoutLineOmitsLineNumber() {
        ApduScript s = new ApduScript();
        s.entries().add(new ApduScript.Entry("00A4", "9000"));
        assertEquals("命中規則（前綴 00A4）→ 回應 9000", s.explainHex("00A40400"));
        assertEquals("命中規則（前綴 00A4）→ 回應 9000", s.explainHex("00 A4 04 00"));
    }

    @Test
    public void explainHexNoMatchAndInvalidApdu() {
        ApduScript s = ApduScript.parse("00A4=9000\n");
        assertEquals("未命中任何規則 → 服務會回 6D00", s.explainHex("00B00000"));
        assertEquals("APDU 格式錯誤（需為非空、偶數長度的 hex）", s.explainHex("xyz"));
        assertEquals("APDU 格式錯誤（需為非空、偶數長度的 hex）", s.explainHex("00A"));
        assertEquals("APDU 格式錯誤（需為非空、偶數長度的 hex）", s.explainHex(""));
        assertEquals("APDU 格式錯誤（需為非空、偶數長度的 hex）", s.explainHex(null));
        assertEquals("APDU 格式錯誤（需為非空、偶數長度的 hex）", s.explainHex("00A4ZZ"));
        // 空腳本：合法 APDU 一律未命中
        assertEquals("未命中任何規則 → 服務會回 6D00", new ApduScript().explainHex("00A40400"));
    }

    // ── 方向 AC：matchEntry ────────────────────────────

    @Test
    public void matchEntryReturnsLongestPrefixEntry() {
        String script = "# 標題\n"
                + "00A40400=9000 # select short\n"
                + "00A4040007A0000002471001=6F0A9000\n"
                + "00CA9F7F=9F7F029000\n";
        ApduScript s = ApduScript.parse(script);
        ApduScript.Entry full = s.matchEntry("00A4040007A0000002471001");
        assertNotNull(full);
        assertEquals(3, full.line);
        assertEquals("00A4040007A0000002471001", full.prefixHex);
        assertEquals("6F0A9000", full.responseHex);
        assertEquals(full.responseHex, s.matchHex("00A4040007A0000002471001"));

        // 只命中短前綴（小寫＋空白／冒號也正規化）且回傳該 Entry
        ApduScript.Entry shortHit = s.matchEntry("00 a4 04 00 02 ab cd");
        assertNotNull(shortHit);
        assertEquals(2, shortHit.line);
        assertEquals("00A40400", shortHit.prefixHex);
        assertEquals("9000", shortHit.responseHex);
        assertEquals("9000", s.matchHex("00A4040002ABCD"));

        ApduScript.Entry other = s.matchEntry("00:CA:9F:7F:00");
        assertNotNull(other);
        assertEquals(4, other.line);
        assertEquals("00CA9F7F", other.prefixHex);
        assertEquals("9F7F029000", other.responseHex);
    }

    @Test
    public void matchEntryReturnsNullWhenNoMatchOrEmptyScript() {
        ApduScript s = ApduScript.parse(SCRIPT);
        assertNull(s.matchEntry("00C00000"));
        assertNull(s.matchEntry(null));
        assertNull(s.matchEntry(""));
        assertNull(new ApduScript().matchEntry("00A40400"));
        assertNull(ApduScript.parse(null).matchEntry("00A40400"));
    }
}
