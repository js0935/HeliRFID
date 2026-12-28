package com.helirfid;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 方向 AG：APDU 規則命中統計（純 Java、不 import Android，可單元測試）。
 * key 為規則前綴 hex（大寫、去空白／冒號），value 為命中次數；只統計命中，未命中不計入。
 * 儲存格式：每行「前綴hex=次數」。
 */
public class ApduRuleStats {

    private ApduRuleStats() {}

    /** 正規化前綴：移除空白與冒號、轉大寫；null／空／非 hex 回 null */
    private static String normalizePrefix(String s) {
        if (s == null) return null;
        String norm = s.replaceAll("[\\s:]", "").toUpperCase(Locale.US);
        if (norm.isEmpty() || !norm.matches("[0-9A-F]+")) return null;
        return norm;
    }

    private static int countOf(Integer v) {
        return v == null ? 0 : Math.max(0, v);
    }

    /**
     * 將 prefixHex 的命中次數 +1（新 key 為 1），回傳新 LinkedHashMap、不改動傳入 map。
     * existing 為 null 視為空；prefixHex 非法（null／空／非 hex）原樣回新 map。
     * maxRules > 0 且新 key 加入後超過上限時，先淘汰次數最少者（同次數取最早加入者）再放入新 key；
     * 既有 key 遞增不觸發淘汰；maxRules <= 0 不限制。
     */
    public static Map<String,Integer> bump(Map<String,Integer> existing, String prefixHex, int maxRules) {
        Map<String,Integer> out = new LinkedHashMap<>();
        if (existing != null) {
            for (Map.Entry<String,Integer> en : existing.entrySet()) {
                if (en.getKey() != null) out.put(en.getKey(), en.getValue());
            }
        }
        String prefix = normalizePrefix(prefixHex);
        if (prefix == null) return out;
        if (out.containsKey(prefix)) {
            out.put(prefix, countOf(out.get(prefix)) + 1);
            return out;
        }
        while (maxRules > 0 && out.size() >= maxRules) {
            String victim = null;
            int min = Integer.MAX_VALUE;
            for (Map.Entry<String,Integer> en : out.entrySet()) {
                int c = countOf(en.getValue());
                if (c < min) {
                    min = c;
                    victim = en.getKey();
                }
            }
            if (victim == null) break;
            out.remove(victim);
        }
        out.put(prefix, 1);
        return out;
    }

    /** 過濾合法項目（非 null／空 key、正整數次數）並依「次數 desc、前綴 asc」排序 */
    private static List<Map.Entry<String,Integer>> sortedValid(Map<String,Integer> stats) {
        List<Map.Entry<String,Integer>> list = new ArrayList<>();
        if (stats != null) {
            for (Map.Entry<String,Integer> en : stats.entrySet()) {
                String k = en.getKey();
                Integer v = en.getValue();
                if (k == null || k.isEmpty()) continue;
                if (v == null || v <= 0) continue;
                list.add(new AbstractMap.SimpleImmutableEntry<>(k, v));
            }
        }
        list.sort((a, b) -> {
            int c = Integer.compare(b.getValue(), a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        return list;
    }

    /** 編碼：每行「前綴hex=次數」，依次數由多到少、同次數前綴字母升冪；null／空回空字串 */
    public static String encode(Map<String,Integer> stats) {
        List<Map.Entry<String,Integer>> list = sortedValid(stats);
        if (list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String,Integer> en : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(en.getKey()).append('=').append(en.getValue());
        }
        return sb.toString();
    }

    /**
     * 解碼：以 \r?\n 切行，每行「前綴hex=次數」；前綴正規化（大寫去空白冒號、需非空只含 hex）、
     * 次數需正整數；重複前綴次數相加；非法行略過；null／空字串回空 map、不丟例外。
     */
    public static Map<String,Integer> decode(String text) {
        Map<String,Integer> out = new LinkedHashMap<>();
        if (text == null || text.isEmpty()) return out;
        String[] lines = text.split("\\r?\\n", -1);
        for (String line : lines) {
            if (line == null) continue;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            String[] parts = trimmed.split("=", -1);
            if (parts.length != 2) continue;
            String prefix = normalizePrefix(parts[0]);
            if (prefix == null) continue;
            int count;
            try {
                count = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException ex) {
                continue;
            }
            if (count <= 0) continue;
            Integer prev = out.get(prefix);
            long sum = (prev == null ? 0L : prev.longValue()) + count;
            out.put(prefix, sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sum);
        }
        return out;
    }

    /**
     * 熱門規則排行：排序同 encode（次數 desc、前綴 asc）；max > 0 只取前 max 筆、max <= 0 全部。
     * 空 map（或無有效項目）回「尚無規則命中統計」；否則每行「1. 前綴 · N 次」。
     */
    public static String formatTop(Map<String,Integer> stats, int max) {
        List<Map.Entry<String,Integer>> list = sortedValid(stats);
        if (list.isEmpty()) return "尚無規則命中統計";
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String,Integer> en : list) {
            if (max > 0 && shown >= max) break;
            if (shown > 0) sb.append('\n');
            shown++;
            sb.append(shown).append(". ").append(en.getKey()).append(" · ")
                    .append(en.getValue()).append(" 次");
        }
        return sb.toString();
    }

    /** 命中次數總和；null／空回 0，略過 null 值、負數視 0 */
    public static int totalHits(Map<String,Integer> stats) {
        if (stats == null || stats.isEmpty()) return 0;
        long sum = 0;
        for (Integer v : stats.values()) {
            if (v != null && v > 0) sum += v;
        }
        return sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sum;
    }
}
