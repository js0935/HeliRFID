package com.helirfid;

/**
 * Memory Dump 讀卡進度／摘要文字（純 Java，可單元測試；方向 AL）：
 * 不 import Android，供 MemoryDumpActivity 於背景執行緒回呼與 UI 顯示使用。
 */
public class DumpReadUi {

    /** 進度百分比（0–100；total <= 0 或 done <= 0 回 0，done >= total 回 100，其餘以 long 計算避免溢位） */
    public static int percent(int done, int total) {
        if (total <= 0 || done <= 0) return 0;
        if (done >= total) return 100;
        return (int) ((long) done * 100 / total);
    }

    /**
     * 讀取進度文字：sectorIndex 為 0 起算；sectorCount <= 0 回「準備讀取…」；
     * 扇區顯示夾在 1..sectorCount、keyTotal 負數視 0、keyTried 夾在 0..keyTotal。
     */
    public static String formatProgress(int sectorIndex, int sectorCount, int keyTried, int keyTotal) {
        if (sectorCount <= 0) return "準備讀取…";
        long shown = (long) sectorIndex + 1;
        int sector = (int) Math.min(Math.max(shown, 1L), (long) sectorCount);
        int total = Math.max(keyTotal, 0);
        int tried = Math.min(Math.max(keyTried, 0), total);
        return "讀取 Sector " + sector + "/" + sectorCount + " · 金鑰 " + tried + "/" + total;
    }

    /** 讀取完成／取消摘要；saved 為 true 時尾接「 · 已更新金鑰庫」 */
    public static String formatSummary(boolean cancelled, int okSectors, int sectorCount,
                                       int keyAHits, int keyBHits, boolean saved) {
        String head = (cancelled ? "已取消：成功 " : "讀取完成：成功 ")
                + okSectors + "/" + sectorCount
                + " 扇區（keyA " + keyAHits + " · keyB " + keyBHits + "）";
        return saved ? head + " · 已更新金鑰庫" : head;
    }

    /** 例外訊息文字：null／空白回「讀取失敗: 未知錯誤」，其餘 trim 後接在「讀取失敗: 」之後 */
    public static String formatFailure(String message) {
        if (message == null || message.trim().isEmpty()) return "讀取失敗: 未知錯誤";
        return "讀取失敗: " + message.trim();
    }
}
