package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 方向 AM 純邏輯：Memory Dump 匯出（真正二進位 .bin／標準 .eml）與 EML 解析 */
public class DumpExportTest {

    private static final String ZERO_LINE = "00000000000000000000000000000000";

    private static byte[] pattern(int block) {
        byte[] b = new byte[16];
        for (int i = 0; i < 16; i++) b[i] = (byte) ((block * 16 + i) & 0xFF);
        return b;
    }

    private static String hexOf(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    private static String hexOf(int block) {
        return hexOf(pattern(block));
    }

    private static byte[] bytesFromHex(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private static DumpItem valid(int sector, int block) {
        return new DumpItem(sector, block, hexOf(pattern(block)), "Data Block");
    }

    private static DumpItem failed(int sector, int block) {
        return new DumpItem(sector, block, "讀取失敗: 無可用金鑰", "Sector " + sector);
    }

    private static List<DumpItem> fullBlocks(int... blocks) {
        List<DumpItem> items = new ArrayList<>();
        for (int b : blocks) items.add(valid(b / 4, b));
        return items;
    }

    private static String grouped(String hex, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 2) {
            if (i > 0) sb.append(sep);
            sb.append(hex, i, i + 2);
        }
        return sb.toString();
    }

    // ── parseHexBlock ───────────────────────────────

    @Test
    public void parseHexBlockAcceptsUppercaseLowercaseAndSeparators() {
        byte[] expected = pattern(0xAB);
        String upper = hexOf(expected);
        String lower = upper.toLowerCase();

        assertArrayEquals(expected, DumpExport.parseHexBlock(upper));
        assertArrayEquals(expected, DumpExport.parseHexBlock(lower));
        assertArrayEquals(expected, DumpExport.parseHexBlock(grouped(upper, " ")));
        assertArrayEquals(expected, DumpExport.parseHexBlock(grouped(lower, ":")));
        assertArrayEquals(expected, DumpExport.parseHexBlock(grouped(upper, ": ")));
        assertArrayEquals(expected, DumpExport.parseHexBlock("  " + upper + "  "));
        assertArrayEquals(expected, DumpExport.parseHexBlock(grouped(upper.substring(0, 16), " ") + " : "
                + grouped(lower.substring(16), " ")));
    }

    @Test
    public void parseHexBlockRejectsInvalidInput() {
        String ok = hexOf(pattern(1));
        assertNull(DumpExport.parseHexBlock(null));
        assertNull(DumpExport.parseHexBlock(""));
        assertNull(DumpExport.parseHexBlock("   "));
        assertNull(DumpExport.parseHexBlock(ok.substring(0, 30)));
        assertNull(DumpExport.parseHexBlock(ok + "AB"));
        assertNull(DumpExport.parseHexBlock(ok.substring(0, 31)));
        assertNull(DumpExport.parseHexBlock("A0B1C2D3E4F5061728394A5B6C7D8E9G"));
        assertNull(DumpExport.parseHexBlock("讀取失敗: 無可用金鑰"));
        assertNull(DumpExport.parseHexBlock("A0B1-C2D3E4F5061728394A5B6C7D8E9F"));
        assertNull(DumpExport.parseHexBlock("１２３４５６７８９０ABCDEF１２３４５６"));
    }

    // ── toBin ───────────────────────────────────────

    @Test
    public void toBinNullOrEmptyReturnsZeroBytes() {
        assertEquals(0, DumpExport.toBin(null).length);
        assertEquals(0, DumpExport.toBin(Collections.emptyList()).length);
    }

    @Test
    public void toBinAllFailureRowsReturnsZeroBytes() {
        List<DumpItem> items = Arrays.asList(
                new DumpItem(-1, -1, "讀取失敗: Tag was lost", "Error"),
                failed(0, 0),
                failed(3, 12),
                new DumpItem(-1, 5, hexOf(pattern(5)), "Error"),       // sector < 0 略過
                new DumpItem(0, -1, hexOf(pattern(6)), "Error")        // block < 0 略過
        );
        assertEquals(0, DumpExport.toBin(items).length);
    }

    @Test
    public void toBinFull32BlockDumpIs512BytesWithCorrectOffsets() {
        List<DumpItem> items = new ArrayList<>();
        for (int b = 0; b < 32; b++) items.add(valid(b / 4, b));

        byte[] bin = DumpExport.toBin(items);
        assertEquals(512, bin.length);
        for (int b = 0; b < 32; b++) {
            byte[] expect = pattern(b);
            assertArrayEquals("block " + b, expect, Arrays.copyOfRange(bin, b * 16, b * 16 + 16));
        }
    }

    @Test
    public void toBinSkipsFailedAndMissingBlocksWhileKeepingOffsets() {
        List<DumpItem> items = Arrays.asList(
                valid(0, 0),
                failed(0, 1),
                // block 2 完全缺失
                valid(0, 3),
                valid(1, 4),
                failed(1, 5),
                valid(1, 6),
                new DumpItem(-1, 20, hexOf(pattern(20)), "Error") // 不應延長輸出長度
        );
        byte[] bin = DumpExport.toBin(items);
        assertEquals(7 * 16, bin.length);
        assertArrayEquals(pattern(0), Arrays.copyOfRange(bin, 0, 16));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(bin, 16, 32));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(bin, 32, 48));
        assertArrayEquals(pattern(3), Arrays.copyOfRange(bin, 48, 64));
        assertArrayEquals(pattern(4), Arrays.copyOfRange(bin, 64, 80));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(bin, 80, 96));
        assertArrayEquals(pattern(6), Arrays.copyOfRange(bin, 96, 112));
    }

    @Test
    public void toBinDuplicateBlockLastValidWins() {
        List<DumpItem> items = Arrays.asList(
                new DumpItem(0, 1, hexOf(pattern(1)), "first"),
                new DumpItem(0, 1, hexOf(pattern(9)), "second"),
                failed(0, 1) // 非法資料列不覆蓋已有效內容
        );
        byte[] bin = DumpExport.toBin(items);
        assertEquals(2 * 16, bin.length);
        assertArrayEquals(new byte[16], Arrays.copyOfRange(bin, 0, 16));
        assertArrayEquals(pattern(9), Arrays.copyOfRange(bin, 16, 32));
    }

    // ── toEml ───────────────────────────────────────

    @Test
    public void toEmlEmptyOrNoValidReturnsEmptyString() {
        assertEquals("", DumpExport.toEml(null));
        assertEquals("", DumpExport.toEml(Collections.emptyList()));
        assertEquals("", DumpExport.toEml(Arrays.asList(failed(0, 0), new DumpItem(-1, -1, "x", "Error"))));
    }

    @Test
    public void toEmlTwoSectorsHasExactStandardFormat() {
        List<DumpItem> items = fullBlocks(0, 1, 2, 3, 4, 5, 6, 7);
        StringBuilder exp = new StringBuilder();
        exp.append("+Sector: 0\n\n");
        for (int b = 0; b < 4; b++) exp.append(hexOf(b)).append('\n');
        exp.append('\n');
        exp.append("+Sector: 1\n\n");
        for (int b = 4; b < 8; b++) exp.append(hexOf(b)).append('\n');

        String eml = DumpExport.toEml(items);
        assertEquals(exp.toString(), eml);
        assertTrue(eml.contains("+Sector: 0"));
        assertTrue(eml.contains("+Sector: 1"));

        String[] lines = eml.split("\n", -1);
        int hexLines = 0;
        for (String line : lines) {
            if (line.length() == 32) hexLines++;
        }
        assertEquals(8, hexLines);
    }

    @Test
    public void toEmlPadsFailedAndMissingBlocksWithZeros() {
        List<DumpItem> items = Arrays.asList(
                valid(0, 0),
                failed(0, 1),
                // block 2 缺失
                valid(0, 3),
                new DumpItem(-1, -1, "讀取失敗: Tag was lost", "Error")
        );
        StringBuilder exp = new StringBuilder();
        exp.append("+Sector: 0\n\n");
        exp.append(hexOf(0)).append('\n');
        exp.append(ZERO_LINE).append('\n');
        exp.append(ZERO_LINE).append('\n');
        exp.append(hexOf(3)).append('\n');

        String eml = DumpExport.toEml(items);
        assertEquals(exp.toString(), eml);
        String[] lines = eml.split("\n", -1);
        // header / 空行 / 4 個 block / 最後空字串
        assertEquals(7, lines.length);
        assertEquals(32, lines[2].length());
        assertEquals(32, lines[3].length());
        assertEquals(32, lines[4].length());
        assertEquals(32, lines[5].length());
    }

    @Test
    public void toEml4KSectorOutputs16BlockLines() {
        List<DumpItem> items = Arrays.asList(
                valid(32, 128),
                failed(32, 140),
                valid(32, 143)
        );
        String eml = DumpExport.toEml(items);
        String[] lines = eml.split("\n", -1);
        assertEquals("+Sector: 32", lines[0]);
        assertEquals("", lines[1]);
        // lines[2..17] 為 16 個 block 行
        assertEquals(hexOf(128), lines[2]);
        for (int i = 1; i < 15; i++) {
            assertEquals("block line " + i, ZERO_LINE, lines[2 + i]);
        }
        assertEquals(hexOf(143), lines[17]);
        assertEquals("", lines[18]);
        assertEquals(19, lines.length);
    }

    // ── parseEml ────────────────────────────────────

    @Test
    public void parseEmlNullOrEmptyReturnsZeroBytes() {
        assertEquals(0, DumpExport.parseEml(null).length);
        assertEquals(0, DumpExport.parseEml("").length);
        assertEquals(0, DumpExport.parseEml("   \n\r\n\t").length);
    }

    @Test
    public void parseEmlRoundTripsToBinWithPartialFailures() {
        List<DumpItem> items = Arrays.asList(
                valid(0, 0),
                failed(0, 1),
                // block 2 缺失
                valid(0, 3),
                valid(1, 4),
                failed(1, 5),
                // block 6 缺失
                valid(1, 7)
        );
        byte[] bin = DumpExport.toBin(items);
        byte[] parsed = DumpExport.parseEml(DumpExport.toEml(items));
        assertEquals(8 * 16, bin.length);
        assertArrayEquals(bin, parsed);
        // 失敗／缺失位置為 0
        assertArrayEquals(new byte[16], Arrays.copyOfRange(parsed, 16, 32));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(parsed, 32, 48));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(parsed, 80, 96));
        assertArrayEquals(new byte[16], Arrays.copyOfRange(parsed, 96, 112));
        assertArrayEquals(pattern(7), Arrays.copyOfRange(parsed, 112, 128));
    }

    @Test
    public void parseEmlAcceptsBareHexLowercaseAndSpacedLines() {
        String upper = hexOf(pattern(0xAB));
        String lowerGrouped = grouped(upper.toLowerCase(), " ");
        String content = "+Sector: 0\n\n"
                + "# comment line\n"
                + lowerGrouped + "\r\n"
                + "讀取失敗: 無可用金鑰\n"
                + "Data Block · keyA 命中\n"
                + upper + "\n"
                + "XYZ\n"
                + "ABC\n";
        byte[] expected = new byte[32];
        System.arraycopy(pattern(0xAB), 0, expected, 0, 16);
        System.arraycopy(pattern(0xAB), 0, expected, 16, 16);
        assertArrayEquals(expected, DumpExport.parseEml(content));
    }

    @Test
    public void parseEmlAcceptsLegacyColonFormatsAndSkipsInvalid() {
        String content = "Block: A0B1C2D3E4F5061728394A5B6C7D8E9F\n"
                + "0: 00112233445566778899AABBCCDDEEFF\n"
                + "Data: 11223344556677889900AABBCCDDEEFF\n"
                + "Block: A0 B1 C2 D3 E4 F5 06 17 28 39 4A 5B 6C 7D 8E 9F\n"
                + "Bad:XYZ\n"
                + "Block: ABC\n"
                + "Block:\n"
                + "Block:   \n"
                + "Block:  GG\n"
                + "0: 123\n";
        byte[] expected = new byte[16 * 4];
        System.arraycopy(bytesFromHex("A0B1C2D3E4F5061728394A5B6C7D8E9F"), 0, expected, 0, 16);
        System.arraycopy(bytesFromHex("00112233445566778899AABBCCDDEEFF"), 0, expected, 16, 16);
        System.arraycopy(bytesFromHex("11223344556677889900AABBCCDDEEFF"), 0, expected, 32, 16);
        System.arraycopy(bytesFromHex("A0B1C2D3E4F5061728394A5B6C7D8E9F"), 0, expected, 48, 16);
        assertArrayEquals(expected, DumpExport.parseEml(content));
    }

    // ── hasExportableData ───────────────────────────

    @Test
    public void hasExportableDataRequiresValidBlock() {
        assertFalse(DumpExport.hasExportableData(null));
        assertFalse(DumpExport.hasExportableData(Collections.emptyList()));
        assertFalse(DumpExport.hasExportableData(Arrays.asList(failed(0, 0), failed(0, 1))));
        assertFalse(DumpExport.hasExportableData(Arrays.asList(
                new DumpItem(-1, 0, hexOf(pattern(0)), "Error"))));
        assertFalse(DumpExport.hasExportableData(Arrays.asList(
                new DumpItem(0, 0, "讀取失敗: IO", "Error"))));
        assertTrue(DumpExport.hasExportableData(Arrays.asList(failed(0, 0), valid(0, 1))));
    }
}
