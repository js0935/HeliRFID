package com.helirfid;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * Memory Dump 讀取結果併入金鑰庫（純 Java，可單元測試；方向 N）：
 * - 全部扇區都完整讀到：組成完整 dump 覆蓋 profile，寫入各扇區找到的 keyA／keyB。
 * - 只有部分扇區讀到：只更新讀到的金鑰；既有 profile.dump 存在時只更新已讀到的 block bytes，
 *   不用殘缺 dump 覆蓋；沒有既有 profile 時建立新 profile（dump 保持空、不寫入部分 block bytes）。
 * - 完全沒讀到任何金鑰：不建立／不改 profile，回 null。
 */
public class DumpSync {

    /** 一次讀卡的結果（block 索引 → 16 bytes；keyA／keyB 為各扇區命中的 hex 或 null） */
    public static class ReadResult {
        public int sectorCount;
        public int totalBlocks;
        public LinkedHashMap<Integer, byte[]> readBlocks = new LinkedHashMap<>();
        public LinkedHashSet<Integer> completeSectors = new LinkedHashSet<>();
        public String[] keyA;
        public String[] keyB;
    }

    /** 是否全部扇區都完整讀到（可組完整 dump） */
    public static boolean isComplete(ReadResult rr) {
        return rr != null && rr.sectorCount > 0 && rr.totalBlocks > 0
                && rr.completeSectors.size() == rr.sectorCount
                && rr.readBlocks.size() >= rr.totalBlocks;
    }

    /**
     * 把讀取結果併入金鑰庫並存檔；回傳存檔後的 profile（沒有可更新內容或存檔失敗回 null）。
     */
    public static CardProfile apply(ProfileStore store, String uid, ReadResult rr) {
        if (store == null || uid == null || uid.isEmpty() || rr == null
                || rr.sectorCount <= 0 || rr.totalBlocks <= 0) {
            return null;
        }
        if (!hasAnyKey(rr)) return null;

        CardProfile p = store.load(uid);
        boolean fresh = (p == null);
        if (fresh) p = new CardProfile(uid, rr.sectorCount, rr.totalBlocks);
        if (p.sectorCount < rr.sectorCount || p.blockCount < rr.totalBlocks) {
            p.sectorCount = Math.max(p.sectorCount, rr.sectorCount);
            p.blockCount = Math.max(p.blockCount, rr.totalBlocks);
            p.ensureSize();
        }

        if (isComplete(rr)) {
            byte[] dump = new byte[rr.totalBlocks * 16];
            for (Map.Entry<Integer, byte[]> e : rr.readBlocks.entrySet()) {
                int b = e.getKey() == null ? -1 : e.getKey();
                byte[] data = e.getValue();
                if (b < 0 || data == null || data.length != 16) continue;
                if ((b + 1) * 16 > dump.length) continue;
                System.arraycopy(data, 0, dump, b * 16, 16);
            }
            p.putDump(dump);
        } else if (!fresh) {
            // 部分讀到：只在既有 profile.dump 上更新讀到的 block（不覆蓋其他內容）
            for (Map.Entry<Integer, byte[]> e : rr.readBlocks.entrySet()) {
                int b = e.getKey() == null ? -1 : e.getKey();
                CardProfile.updateProfileBlock(p, b, e.getValue());
            }
        }

        for (int s = 0; s < rr.sectorCount; s++) {
            String a = rr.keyA != null && s < rr.keyA.length ? rr.keyA[s] : null;
            String b = rr.keyB != null && s < rr.keyB.length ? rr.keyB[s] : null;
            if ((a != null && !a.isEmpty()) || (b != null && !b.isEmpty())) p.putKey(s, a, b);
        }
        if (fresh && !isComplete(rr)) {
            // 全新 profile 且只讀到部分扇區：不留下零填充的假 dump
            p.dump = new byte[0];
        }
        return store.save(p) ? p : null;
    }

    private static boolean hasAnyKey(ReadResult rr) {
        if (rr.keyA != null) for (String k : rr.keyA) if (k != null && !k.isEmpty()) return true;
        if (rr.keyB != null) for (String k : rr.keyB) if (k != null && !k.isEmpty()) return true;
        return false;
    }
}
