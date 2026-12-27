package com.helirfid;

/**
 * Darkside（common prefix）攻擊的純運算部分（不依賴 Android，可單元測試）。
 */
public final class DarksideCore {

    private DarksideCore() {}

    /** 由 8 個 NACK keystream 與 parity 產生候選狀態（扁平 [odd, even, ...]） */
    public static int[] candidates(int pfx, int rr, int[] ks, int[][] par) {
        return Crapto1.lfsrCommonPrefix(pfx, rr, ks, par);
    }

    /**
     * 把候選狀態（已餵入 tag nonce）回滾成金鑰：rollback(nt ^ uid) → getLfsr。
     * 回傳每個候選的 12 碼 hex 金鑰（大寫）。
     */
    public static String[] keysFromStates(int[] states, int nt, int uid) {
        int n = states.length / 2;
        String[] keys = new String[n];
        int in = nt ^ uid;
        for (int i = 0; i < n; i++) {
            Crapto1.State s = new Crapto1.State(states[i * 2], states[i * 2 + 1]);
            Crapto1.lfsrRollbackWord(s, in, 0);
            long lfsr = Crapto1.getLfsr(s);
            keys[i] = String.format("%012X", lfsr);
        }
        return keys;
    }

    /** parity 位元（8 列 × 8 位）打包成 8 個 byte，方便除錯輸出 */
    public static int[] packParity(int[][] par) {
        int[] out = new int[8];
        for (int i = 0; i < 8; i++) {
            int v = 0;
            for (int j = 0; j < 8; j++) v = (v << 1) | (par[i][j] & 1);
            out[i] = v;
        }
        return out;
    }
}
