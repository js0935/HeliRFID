package com.helirfid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 寫卡計畫（純邏輯，可單元測試）：
 * - 決定哪些 block 要寫（有 key 的扇區、可選是否含 trailer）
 * - 提供寫後驗證比對（expected vs read-back）
 * 實際 NFC I/O 在 CardWriter（Android）。
 */
public final class WritePlan {

    private WritePlan() {}

    /** 每個扇區的 block 數（1K：4；4K 的 sector 32–39：16） */
    public static int sectorBlockCount(int sector) {
        return sector < 32 ? 4 : 16;
    }

    /** 扇區第一個 block（1K：sector*4；4K 的 sector 32+：128 + (sector-32)*16） */
    public static int sectorFirstBlock(int sector) {
        return sector < 32 ? sector * 4 : 128 + (sector - 32) * 16;
    }

    public static class BlockOp {
        public int block;
        public int sector;
        public boolean trailer;
        public boolean keyA;
        public String keyHex;
        public byte[] data = new byte[16];
    }

    public static class Plan {
        public final List<BlockOp> ops = new ArrayList<>();
        public final List<Integer> skippedNoKey = new ArrayList<>();
        public final List<Integer> skippedTrailer = new ArrayList<>();
        public int totalBlocks;
        public int trailerBlocks;
    }

    /**
     * 產生寫卡計畫。
     *
     * @param dump          要寫入的 dump（長度需 >= blockCount*16）
     * @param sectorCount   扇區數
     * @param blockCount    block 數
     * @param keyA          每扇區 key A（可為 null）
     * @param keyB          每扇區 key B（可為 null）
     * @param includeTrailer 是否包含 sector trailer（block 3/7/…）
     */
    public static Plan build(byte[] dump, int sectorCount, int blockCount,
                             String[] keyA, String[] keyB, boolean includeTrailer) {
        Plan p = new Plan();
        if (dump == null || sectorCount <= 0) return p;

        for (int s = 0; s < sectorCount; s++) {
            String ka = keyA != null && s < keyA.length ? keyA[s] : null;
            String kb = keyB != null && s < keyB.length ? keyB[s] : null;
            String useKey = null;
            boolean useA = true;
            if (ka != null && !ka.isEmpty()) {
                useKey = ka;
                useA = true;
            } else if (kb != null && !kb.isEmpty()) {
                useKey = kb;
                useA = false;
            }
            if (useKey == null) {
                p.skippedNoKey.add(s);
                continue;
            }
            int first = sectorFirstBlock(s);
            int n = sectorBlockCount(s);
            int trailer = first + n - 1;
            for (int i = 0; i < n; i++) {
                int b = first + i;
                if (b >= blockCount) break;
                boolean isTrailer = (b == trailer);
                p.totalBlocks++;
                if (isTrailer) p.trailerBlocks++;
                if (isTrailer && !includeTrailer) {
                    p.skippedTrailer.add(b);
                    continue;
                }
                if (b * 16 + 16 > dump.length) continue;
                BlockOp op = new BlockOp();
                op.block = b;
                op.sector = s;
                op.trailer = isTrailer;
                op.keyA = useA;
                op.keyHex = useKey.toUpperCase(Locale.US);
                System.arraycopy(dump, b * 16, op.data, 0, 16);
                p.ops.add(op);
            }
        }
        return p;
    }

    /** 寫後驗證：回傳與 expected 不一致的 block 編號（只檢查計畫內要寫的 block） */
    public static List<Integer> verify(byte[] expected, byte[] actual, Plan plan) {
        List<Integer> bad = new ArrayList<>();
        if (expected == null || actual == null || plan == null) return bad;
        for (BlockOp op : plan.ops) {
            int off = op.block * 16;
            if (off + 16 > expected.length || off + 16 > actual.length) {
                bad.add(op.block);
                continue;
            }
            for (int i = 0; i < 16; i++) {
                if (expected[off + i] != actual[off + i]) {
                    bad.add(op.block);
                    break;
                }
            }
        }
        return bad;
    }

    /**
     * 備份計畫（方向 Q）：寫卡前先讀回卡片用。
     * 只含有 key 的扇區、一律跳過 trailer（備份資料 block；trailer 是可重建的 key/access bits）。
     */
    public static Plan buildBackup(byte[] dump, int sectorCount, int blockCount, String[] keyA, String[] keyB) {
        return build(dump, sectorCount, blockCount, keyA, keyB, false);
    }

    /**
     * 還原計畫（方向 Q）：用備份 dump 寫回卡片。
     * includeTrailer 由呼叫端決定（通常沿用原本的寫入計畫設定）。
     */
    public static Plan buildRestore(byte[] backupDump, int sectorCount, int blockCount,
                                    String[] keyA, String[] keyB, boolean includeTrailer) {
        return build(backupDump, sectorCount, blockCount, keyA, keyB, includeTrailer);
    }

    /** 單一 block 比對 */
    public static boolean sameBlock(byte[] a, int aOff, byte[] b, int bOff) {
        if (a == null || b == null) return false;
        if (aOff + 16 > a.length || bOff + 16 > b.length) return false;
        for (int i = 0; i < 16; i++) if (a[aOff + i] != b[bOff + i]) return false;
        return true;
    }
}
