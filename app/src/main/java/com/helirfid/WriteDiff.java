package com.helirfid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 寫卡前差異預覽（純邏輯，可單元測試）：
 * 比對「目前卡片內容（寫前備份讀回的 dump）」與「WritePlan 要寫的資料」。
 */
public final class WriteDiff {

    private WriteDiff() {}

    public static class Change {
        public int block;
        public byte[] oldData = new byte[16];
        public byte[] newData = new byte[16];
    }

    public static class Diff {
        public final List<Change> changed = new ArrayList<>();
        public int unchanged = 0;
        public int compared = 0;
        public boolean comparable = true;
        public String note = "";
    }

    /**
     * 比對目前卡內容與計畫。
     *
     * @param current 目前卡片內容（備份 dump）；null 或長度不足 → comparable=false
     * @param plan    寫卡計畫（只比對計畫內的 block，trailer 若在計畫內也比）
     */
    public static Diff compute(byte[] current, WritePlan.Plan plan) {
        Diff d = new Diff();
        if (plan == null || plan.ops.isEmpty()) {
            d.note = "沒有要寫的 block";
            return d;
        }
        if (current == null) {
            d.comparable = false;
            d.note = "無法比較（讀不到卡片內容）";
            return d;
        }
        int shortCount = 0;
        for (WritePlan.BlockOp op : plan.ops) {
            int off = op.block * 16;
            if (off + 16 > current.length) {
                shortCount++;
                continue;
            }
            d.compared++;
            boolean same = true;
            for (int i = 0; i < 16; i++) {
                if (current[off + i] != op.data[i]) {
                    same = false;
                    break;
                }
            }
            if (same) {
                d.unchanged++;
            } else {
                Change c = new Change();
                c.block = op.block;
                System.arraycopy(current, off, c.oldData, 0, 16);
                System.arraycopy(op.data, 0, c.newData, 0, 16);
                d.changed.add(c);
            }
        }
        if (shortCount > 0) {
            d.comparable = false;
            d.note = "部分 block 無法比較（目前卡內容長度不足，缺 " + shortCount + " 個）";
        }
        return d;
    }

    /** 給 UI 顯示的文字（最多列 limit 筆變動） */
    public static String describe(Diff d, int limit) {
        if (d == null) return "無法比較（讀不到卡片內容）";
        if (d.compared == 0 && d.changed.isEmpty()) {
            return d.note.isEmpty() ? "沒有要寫的 block" : d.note;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("會變動 ").append(d.changed.size()).append(" 個 block（不變 ").append(d.unchanged).append(" 個）");
        if (!d.comparable) sb.append(" · ").append(d.note);
        int n = Math.min(limit, d.changed.size());
        for (int i = 0; i < n; i++) {
            Change c = d.changed.get(i);
            sb.append('\n').append(String.format(Locale.US, "B%02d  %s → %s", c.block,
                    NfcUid.hex(c.oldData), NfcUid.hex(c.newData)));
        }
        if (d.changed.size() > n) {
            sb.append("\n… 還有 ").append(d.changed.size() - n).append(" 個");
        }
        return sb.toString();
    }
}
