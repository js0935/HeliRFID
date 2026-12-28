package com.helirfid;

/**
 * WriteActivity「寫入區塊」背景流程的純邏輯（方向 S，無 Android 相依、可單元測試）：
 * 進度文字與結果文字組合。
 */
public final class WriteUi {

    private WriteUi() {}

    public static final String CANCELLED = "已取消（未寫入）";

    /**
     * 進度文字：total <= 0 → 「嘗試金鑰中…」；否則「嘗試金鑰 tried/total」
     * （tried 夾在 0..total）。
     */
    public static String formatProgress(int tried, int total) {
        if (total <= 0) return "嘗試金鑰中…";
        int t = Math.max(0, Math.min(tried, total));
        return "嘗試金鑰 " + t + "/" + total;
    }

    /**
     * 步驟進度文字：label 為 null／空 → 用「進度」；total <= 0 → 「label…」；
     * 否則「label done/total」（done 夾在 0..total），例如「格式化頁面 5/40」。
     */
    public static String formatSteps(String label, int done, int total) {
        String l = (label == null || label.trim().isEmpty()) ? "進度" : label;
        if (total <= 0) return l + "…";
        int d = Math.max(0, Math.min(done, total));
        return l + " " + d + "/" + total;
    }

    /**
     * 把 NFCWriter.writeMifareBlock 的原始結果組合成顯示文字。
     * 成功（rawResult 等於「區塊 block 寫入成功」）時依金鑰庫狀態附加一行；
     * 其他結果（含取消／錯誤）原樣回傳；null → 空字串。
     */
    public static String resultText(String rawResult, int block,
                                    boolean profileExists, boolean profileUpdated) {
        if (rawResult == null) return "";
        String success = "區塊 " + block + " 寫入成功";
        if (!rawResult.equals(success)) return rawResult;
        if (!profileExists) return rawResult + "\n金鑰庫沒有這張卡（僅寫入）";
        if (profileUpdated) return rawResult + "\n已更新金鑰庫 dump";
        return rawResult + "\n金鑰庫 dump 未更新（缺少 dump 或 block 超出範圍）";
    }
}
