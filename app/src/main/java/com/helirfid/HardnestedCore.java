package com.helirfid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Hardnested 核心（方向 E 第二階段，純 Java；尚未接 UI）。
 *
 * 資料模型（與 C 版 crapto1 / mfoc nested 對照過，向量見 HardnestedCoreTest）：
 * <pre>
 *   uid4  = UID 最後 4 bytes（big-endian）
 *   in    = nt ^ uid4
 *   ks    = crypto1_word(create(key), in, 0)          // 32-bit keystream
 *   ntEnc = nt ^ ks
 *   par   = 4 個 parity bits 放在 bit7..bit4（bit7=byte0 … bit4=byte3），低 4 bits 保留 0
 *           par_i = filter(state_after_byte_i) ^ parity(nt_byte_i)
 * </pre>
 *
 * 還原流程：
 * <ol>
 *   <li>ks = ntEnc ^ nt</li>
 *   <li>Crapto1.lfsrRecovery32(ks, in) → 候選狀態（狀態為「餵完 in 之後」，高位可能帶雜訊）</li>
 *   <li>parity 過濾：每個候選狀態 rollback(in) → 重播 4 個 byte 算 parity，與樣本 par 比對
 *       （byte0..2 的 parity 由 ks 的 bit 8/16/24 決定，byte3 用到 ks bit 32 → 真正過濾約一半）</li>
 *   <li>候選狀態 → rollback(in) → getLfsr → 48-bit key（12 碼 hex）</li>
 *   <li>多筆樣本：各自算出 key 集合後取交集</li>
 * </ol>
 */
public final class HardnestedCore {

    private HardnestedCore() {}

    public static class Result {
        /** 交集後的 key（12 碼 hex 字串，大寫） */
        public final List<String> keys = new ArrayList<>();
        /** 交集後的 key（48-bit 數值） */
        public final List<Long> keyValues = new ArrayList<>();
        /** 第一筆樣本：lfsrRecovery32 回傳的候選數 */
        public int recovered = 0;
        /** 第一筆樣本：通過 parity 過濾的候選數 */
        public int parityFiltered = 0;
        /** 用了幾筆樣本 */
        public int sampleCount = 0;
        /** 是否被使用者取消 */
        public boolean cancelled = false;
        /** 每筆樣本過濾後的候選 key 數 */
        public final List<Integer> perSampleKeys = new ArrayList<>();

        public boolean found() {
            return !keys.isEmpty();
        }

        public String summary() {
            return "樣本 " + sampleCount + " 筆 → 候選 " + recovered + "，parity 後 " + parityFiltered
                    + "，交集 key " + keys.size()
                    + (keys.size() == 1 ? "：" + keys.get(0) : "");
        }
    }

    // ── 基本換算 ─────────────────────────────────────────

    /** 樣本的 keystream：ks = ntEnc ^ nt */
    public static int keystream(HardnestedSample.Auth a) {
        if (a == null) return 0;
        return a.ntEnc ^ a.nt;
    }

    /** UID 最後 4 bytes（big-endian）；不足 4 bytes 回 0 */
    public static int uidWord(String uid) {
        if (uid == null) return 0;
        String h = uid.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
        if (h.length() < 8) return 0;
        String last8 = h.substring(h.length() - 8);
        return (int) Long.parseLong(last8, 16);
    }

    // ── 候選狀態 ─────────────────────────────────────────

    /** 由一筆樣本還原候選狀態（扁平 [odd, even, ...]，未過 parity） */
    public static int[] candidates(HardnestedSample.Auth a, int uid4) {
        if (a == null) return new int[0];
        int ks = keystream(a);
        int in = a.nt ^ uid4;
        return Crapto1.lfsrRecovery32(ks, in);
    }

    /**
     * 由候選狀態重算 4 個 parity bits（bit7=byte0 … bit4=byte3，低 4 bits 為 0）。
     * 候選狀態是「餵完 in 之後」的狀態，所以先 rollback(in) 回到 key 狀態再重播。
     */
    public static int parityBits(int odd, int even, int in, int nt) {
        Crapto1.State s = new Crapto1.State(odd & 0xFFFFFF, even & 0xFFFFFF);
        Crapto1.lfsrRollbackWord(s, in, 0);
        int par = 0;
        for (int i = 0; i < 4; i++) {
            int shift = 8 * (3 - i);
            Crapto1.crypto1Byte(s, (in >>> shift) & 0xFF, 0);
            int ksPar = Crapto1.filter(s.odd);
            int p = ksPar ^ Crapto1.parity((nt >>> shift) & 0xFF);
            par |= (p & 1) << (7 - i);
        }
        return par;
    }

    /** parity 比對（只比 bit7..bit4，低 4 bits 保留不看） */
    public static boolean parityMatches(int odd, int even, int in, int nt, int samplePar) {
        return (parityBits(odd, even, in, nt) & 0xF0) == (samplePar & 0xF0);
    }

    /** 候選狀態 → 48-bit key（rollback(in) → getLfsr） */
    public static long keyFromState(int odd, int even, int in) {
        Crapto1.State s = new Crapto1.State(odd & 0xFFFFFF, even & 0xFFFFFF);
        Crapto1.lfsrRollbackWord(s, in, 0);
        return Crapto1.getLfsr(s);
    }

    public static String keyHex(long key) {
        return String.format(Locale.US, "%012X", key & 0xFFFFFFFFFFFFL);
    }

    // ── 單筆樣本 ─────────────────────────────────────────

    /** 過濾後的候選狀態（扁平 [odd, even, ...]） */
    public static int[] filterByParity(int[] states, int in, int nt, int samplePar) {
        if (states == null) return new int[0];
        int n = states.length / 2;
        int[] tmp = new int[states.length];
        int m = 0;
        for (int i = 0; i < n; i++) {
            int odd = states[i * 2];
            int even = states[i * 2 + 1];
            if (parityMatches(odd, even, in, nt, samplePar)) {
                tmp[m * 2] = odd;
                tmp[m * 2 + 1] = even;
                m++;
            }
        }
        int[] out = new int[m * 2];
        System.arraycopy(tmp, 0, out, 0, m * 2);
        return out;
    }

    /** 單筆樣本的候選 key（已過 parity；去重） */
    public static long[] keysForAuth(HardnestedSample.Auth a, int uid4, int[] statsOut) {
        if (a == null) return new long[0];
        int in = a.nt ^ uid4;
        int[] states = candidates(a, uid4);
        int[] filtered = filterByParity(states, in, a.nt, a.par);
        if (statsOut != null && statsOut.length >= 2) {
            statsOut[0] = states.length / 2;
            statsOut[1] = filtered.length / 2;
        }
        Set<Long> keys = new HashSet<>();
        for (int i = 0; i < filtered.length / 2; i++) {
            keys.add(keyFromState(filtered[i * 2], filtered[i * 2 + 1], in));
        }
        long[] out = new long[keys.size()];
        int k = 0;
        for (long v : keys) out[k++] = v;
        return out;
    }

    // ── 多筆樣本交集 ─────────────────────────────────────

    /** 進度回報（UI 用） */
    public interface Progress {
        void onProgress(String msg);
    }

    public static Result solve(HardnestedSample sample) {
        return solve(sample, null, null);
    }

    public static Result solve(HardnestedSample sample,
                               java.util.concurrent.atomic.AtomicBoolean cancel, Progress p) {
        if (sample == null) return new Result();
        return solve(sample.uid, sample.auths, cancel, p);
    }

    public static Result solve(String uid, List<HardnestedSample.Auth> auths) {
        return solve(uid, auths, null, null);
    }

    public static Result solve(String uid, List<HardnestedSample.Auth> auths,
                               java.util.concurrent.atomic.AtomicBoolean cancel, Progress p) {
        Result r = new Result();
        if (auths == null || auths.isEmpty()) return r;
        int uid4 = uidWord(uid);
        r.sampleCount = auths.size();

        Set<Long> common = null;
        for (int si = 0; si < auths.size(); si++) {
            if (cancel != null && cancel.get()) {
                r.cancelled = true;
                break;
            }
            HardnestedSample.Auth a = auths.get(si);
            if (a == null) continue;
            if (p != null) p.onProgress("樣本 " + (si + 1) + "/" + auths.size() + "：還原候選狀態…");
            int[] stats = new int[2];
            long[] keys = keysForAuth(a, uid4, stats);
            r.perSampleKeys.add(keys.length);
            if (r.recovered == 0) {
                r.recovered = stats[0];
                r.parityFiltered = stats[1];
            }
            if (p != null) {
                p.onProgress("樣本 " + (si + 1) + "/" + auths.size() + "：候選 " + stats[0]
                        + " → parity 後 " + stats[1] + "（key " + keys.length + " 把）");
            }
            if (cancel != null && cancel.get()) {
                r.cancelled = true;
                break;
            }
            if (common == null) {
                common = new HashSet<>();
                for (long k : keys) common.add(k);
            } else {
                Set<Long> next = new HashSet<>();
                Set<Long> cur = new HashSet<>();
                for (long k : keys) cur.add(k);
                for (long k : common) if (cur.contains(k)) next.add(k);
                common = next;
            }
            if (p != null) p.onProgress("交集：" + common.size() + " 把 key");
            if (common.isEmpty()) break;
        }
        if (common != null && !r.cancelled) {
            for (long k : common) {
                r.keyValues.add(k);
                r.keys.add(keyHex(k));
            }
        }
        return r;
    }
}
