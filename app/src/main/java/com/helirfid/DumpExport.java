package com.helirfid;

import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Memory Dump 匯出／匯入純邏輯（方向 AM；不 import Android）：
 * - toBin：真正二進位 dump（16 bytes/block，以 block 索引定位，失敗／跳號位置補 0）。
 * - toEml：標準 EML 文字（+Sector 標頭＋空行＋每個 block 一行 32 碼大寫 hex，失敗／跳號補 32 個 '0'）。
 * - parseEml：容錯解析標準 EML（裸 hex 行、舊「Block: HEX」／「0: HEX」格式、略過標頭／註解／空白／失敗文字）。
 */
public class DumpExport {

    private static final String ZERO_LINE = "00000000000000000000000000000000";

    /** 解析單一 block 的 hex：移除所有空白與冒號後，須為 32 碼合法 hex（大小寫皆可），否則回 null */
    public static byte[] parseHexBlock(String data) {
        if (data == null) return null;
        String clean = data.replaceAll("[\\s:]", "");
        if (clean.length() != 32) return null;
        byte[] out = new byte[16];
        for (int i = 0; i < 16; i++) {
            int hi = hexVal(clean.charAt(i * 2));
            int lo = hexVal(clean.charAt(i * 2 + 1));
            if (hi < 0 || lo < 0) return null;
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    /** 只採用 sector >= 0、block >= 0 且 data 為合法 16 bytes hex 的項目；轉成 block 對齊的原始二進位 */
    public static byte[] toBin(List<DumpItem> items) {
        if (items == null || items.isEmpty()) return new byte[0];
        Map<Integer, byte[]> byBlock = new LinkedHashMap<>();
        int maxBlock = -1;
        for (DumpItem item : items) {
            if (item == null) continue;
            if (item.getSector() < 0 || item.getBlock() < 0) continue;
            byte[] bytes = parseHexBlock(item.getData());
            if (bytes == null) continue;
            byBlock.put(item.getBlock(), bytes);
            if (item.getBlock() > maxBlock) maxBlock = item.getBlock();
        }
        if (maxBlock < 0) return new byte[0];
        byte[] out = new byte[(maxBlock + 1) * 16];
        for (Map.Entry<Integer, byte[]> e : byBlock.entrySet()) {
            System.arraycopy(e.getValue(), 0, out, e.getKey() * 16, 16);
        }
        return out;
    }

    /** 轉成標準 EML 文字；只輸出有有效 block 的扇區，依扇區與 block 升冪，失敗／跳號位置補 32 個 '0' */
    public static String toEml(List<DumpItem> items) {
        if (items == null || items.isEmpty()) return "";
        TreeMap<Integer, TreeMap<Integer, byte[]>> bySector = new TreeMap<>();
        for (DumpItem item : items) {
            if (item == null) continue;
            int sector = item.getSector();
            int block = item.getBlock();
            if (sector < 0 || block < 0) continue;
            byte[] bytes = parseHexBlock(item.getData());
            if (bytes == null) continue;
            TreeMap<Integer, byte[]> blocks = bySector.get(sector);
            if (blocks == null) {
                blocks = new TreeMap<>();
                bySector.put(sector, blocks);
            }
            blocks.put(block, bytes); // 重複 block 後者覆蓋前者
        }
        if (bySector.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        boolean firstSector = true;
        for (Map.Entry<Integer, TreeMap<Integer, byte[]>> se : bySector.entrySet()) {
            int sector = se.getKey();
            TreeMap<Integer, byte[]> blocks = se.getValue();
            if (!firstSector) sb.append('\n');
            firstSector = false;
            sb.append("+Sector: ").append(sector).append('\n');
            sb.append('\n');
            int start, count;
            if (sector <= 31) {
                start = sector * 4;
                count = 4;
            } else if (sector <= 39) {
                start = 128 + (sector - 32) * 16;
                count = 16;
            } else {
                start = blocks.firstKey();
                count = blocks.lastKey() - start + 1;
            }
            for (int b = start; b < start + count; b++) {
                byte[] bytes = blocks.get(b);
                if (bytes == null) {
                    sb.append(ZERO_LINE);
                } else {
                    appendHex(sb, bytes);
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /** 解析 EML 文字成 bytes（依資料行出現順序串接）；容錯、不丟例外，無資料回 0 bytes */
    public static byte[] parseEml(String content) {
        if (content == null || content.isEmpty()) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String[] lines = content.split("\\r?\\n");
        for (String raw : lines) {
            if (raw == null) continue;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("+") || line.startsWith("#")) continue;

            int colon = line.indexOf(':');
            if (colon >= 0) {
                // 舊格式「Block: HEX」／「0: HEX」：冒號後需緊接空白
                if (colon + 1 >= line.length() || !Character.isWhitespace(line.charAt(colon + 1))) continue;
                String hex = line.substring(colon + 1).replaceAll("\\s", "");
                appendHexBytes(out, hex);
            } else {
                String hex = line.replaceAll("\\s", "");
                appendHexBytes(out, hex);
            }
        }
        return out.toByteArray();
    }

    /** 是否有可匯出的有效 block（toBin 長度 > 0） */
    public static boolean hasExportableData(List<DumpItem> items) {
        return toBin(items).length > 0;
    }

    // ── 內部工具 ─────────────────────────────────────

    private static void appendHexBytes(ByteArrayOutputStream out, String hex) {
        if (hex == null || hex.isEmpty() || (hex.length() & 1) != 0) return;
        for (int i = 0; i < hex.length(); i += 2) {
            int hi = hexVal(hex.charAt(i));
            int lo = hexVal(hex.charAt(i + 1));
            if (hi < 0 || lo < 0) return;
        }
        for (int i = 0; i < hex.length(); i += 2) {
            int hi = hexVal(hex.charAt(i));
            int lo = hexVal(hex.charAt(i + 1));
            out.write((hi << 4) | lo);
        }
    }

    private static int hexVal(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    }

    private static void appendHex(StringBuilder sb, byte[] bytes) {
        final char[] HEX = "0123456789ABCDEF".toCharArray();
        for (byte b : bytes) {
            sb.append(HEX[(b >> 4) & 0x0F]).append(HEX[b & 0x0F]);
        }
    }
}
