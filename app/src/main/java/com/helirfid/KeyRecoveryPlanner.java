package com.helirfid;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 方向 AP：金鑰恢復徹底化的純邏輯（不 import Android，可單元測試）。
 * - 合併字典來源（內建／常見／檔案／auto_keys／暴力）並統計重複與無效金鑰
 * - 缺漏扇區計算、壓縮顯示（0–2, 5, 7–9）
 * - 依目前進度給出下一步建議
 */
public final class KeyRecoveryPlanner {

    private KeyRecoveryPlanner() {}

    /** 字典合併結果（不可修改） */
    public static class DictionaryMerge {
        /** 正規化大寫、去重、保留首次出現順序 */
        public final List<String> keys;
        /** 金鑰 → 首個來源標籤（保留首次出現；標籤缺少或 null 用 ""） */
        public final Map<String, String> sources;
        /** 輸入總筆數 */
        public final int total;
        /** 合法且首次出現的金鑰數（= keys.size()） */
        public final int unique;
        /** 非法（null、空白、非 12 碼 hex）筆數 */
        public final int invalid;
        /** 合法但重複的筆數（依正規化後比對） */
        public final int duplicates;

        public DictionaryMerge(List<String> keys, Map<String, String> sources,
                               int total, int invalid, int duplicates) {
            this.keys = Collections.unmodifiableList(new ArrayList<>(keys));
            this.sources = Collections.unmodifiableMap(new LinkedHashMap<>(sources));
            this.total = total;
            this.unique = this.keys.size();
            this.invalid = invalid;
            this.duplicates = duplicates;
        }
    }

    /**
     * 合併多來源字典（keys 與 labels 平行）。
     * 金鑰以 {@link KeyCandidates#normalize(String)} 正規化；非法略過並計數，
     * 重複保留首次出現（含首次的空標籤）並計數；不改動傳入清單。
     */
    public static DictionaryMerge merge(List<String> hexKeys, List<String> labels) {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        int total = 0;
        int invalid = 0;
        int duplicates = 0;
        if (hexKeys != null) {
            total = hexKeys.size();
            for (int i = 0; i < hexKeys.size(); i++) {
                String norm = KeyCandidates.normalize(hexKeys.get(i));
                if (norm == null) {
                    invalid++;
                    continue;
                }
                if (map.containsKey(norm)) {
                    duplicates++;
                    continue;
                }
                String label = null;
                if (labels != null && i < labels.size()) label = labels.get(i);
                map.put(norm, label == null ? "" : label);
            }
        }
        return new DictionaryMerge(new ArrayList<>(map.keySet()), map, total, invalid, duplicates);
    }

    /** 0..sectorCount-1 中尚未找到的扇區（升冪）；sectorCount <= 0 或 found 為 null 皆安全 */
    public static List<Integer> missingSectors(int sectorCount, Collection<Integer> found) {
        List<Integer> missing = new ArrayList<>();
        if (sectorCount <= 0) return missing;
        Set<Integer> foundSet = new HashSet<>();
        if (found != null) {
            for (Integer s : found) {
                if (s != null) foundSet.add(s);
            }
        }
        for (int s = 0; s < sectorCount; s++) {
            if (!foundSet.contains(s)) missing.add(s);
        }
        return missing;
    }

    /**
     * 壓縮扇區清單：排序去重後，連續 3 個以上顯示「a–b」，2 個顯示「a, b」，
     * 例如 [0,1,2,5,7,8] → "0–2, 5, 7, 8"；空或全為負數回 "無"。
     */
    public static String formatSectorList(List<Integer> sectors) {
        if (sectors == null || sectors.isEmpty()) return "無";
        TreeSet<Integer> sorted = new TreeSet<>();
        for (Integer s : sectors) {
            if (s != null && s >= 0) sorted.add(s);
        }
        if (sorted.isEmpty()) return "無";
        List<Integer> list = new ArrayList<>(sorted);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < list.size()) {
            int start = list.get(i);
            int end = start;
            int j = i + 1;
            while (j < list.size() && list.get(j) == end + 1) {
                end = list.get(j);
                j++;
            }
            if (sb.length() > 0) sb.append(", ");
            int run = end - start + 1;
            if (run >= 3) {
                sb.append(start).append("–").append(end);
            } else if (run == 2) {
                sb.append(start).append(", ").append(end);
            } else {
                sb.append(start);
            }
            i = j;
        }
        return sb.toString();
    }

    /** 缺漏扇區摘要，例如「已找到 12/16 扇區 · 尚缺 4 個：0, 3–5」或「全部 16 個扇區已找到金鑰」 */
    public static String missingSummary(int sectorCount, Collection<Integer> found) {
        if (sectorCount <= 0) return "尚未取得扇區數（請貼卡掃描）";
        List<Integer> missing = missingSectors(sectorCount, found);
        if (missing.isEmpty()) return "全部 " + sectorCount + " 個扇區已找到金鑰";
        int foundCount = sectorCount - missing.size();
        return "已找到 " + foundCount + "/" + sectorCount + " 扇區 · 尚缺 " + missing.size()
                + " 個：" + formatSectorList(missing);
    }

    /**
     * 依目前找到的扇區數給出下一步建議（純文字）。
     * foundCount 會被夾在 0..sectorCount。
     */
    public static String nextStep(int sectorCount, int foundCount) {
        if (sectorCount <= 0) return "請先貼卡掃描 MIFARE Classic 卡片";
        int found = Math.max(0, Math.min(foundCount, sectorCount));
        int missing = sectorCount - found;
        if (missing == 0) return "全部扇區已找到金鑰：可寫回金鑰庫或儲存恢復的金鑰";
        if (found == 0) {
            return "尚未找到金鑰：確認完整字典（含自訂 .keys／auto_keys）後重掃；仍找不到時按「Darkside 攻擊」或匯入 hardnested 樣本";
        }
        return "尚有 " + missing + " 個扇區未找到：按「Nested 攻擊」用已找到金鑰嘗試；若失敗或回報不支援，改用「hardnested 樣本」離線求解";
    }
}
