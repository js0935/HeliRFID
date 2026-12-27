package com.helirfid;

/**
 * crapto1（Crypto1）Java 移植 — 參考 nfc-tools/mfoc 的 crapto1.c / crypto1.c（GPL-2.0）。
 *
 * 內容：Crypto1 LFSR（odd/even）、filter/parity、crypto1_bit/byte/word、prng_successor、
 *       lfsr_rollback_bit/byte/word、lfsr_recovery32（從 32-bit keystream 還原狀態）、
 *       nonce_distance / validate_prng_nonce。
 */
public final class Crapto1 {

    public static final int LF_POLY_ODD = 0x29CE5C;
    public static final int LF_POLY_EVEN = 0x870804;

    private Crapto1() {}

    public static final class State {
        public int odd;
        public int even;

        public State() {}

        public State(int odd, int even) {
            this.odd = odd;
            this.even = even;
        }
    }

    // ── 基本位元運算 ─────────────────────────────────────

    public static int bit(int x, int n) {
        return (x >>> n) & 1;
    }

    public static int bebit(int x, int n) {
        return bit(x, n ^ 24);
    }

    public static int parity(int x) {
        x ^= x >>> 16;
        x ^= x >>> 8;
        x ^= x >>> 4;
        return (0x6996 >>> (x & 0xf)) & 1;
    }

    public static int filter(int x) {
        int f;
        f = (0xf22c0 >>> (x & 0xf)) & 16;
        f |= (0x6c9c0 >>> ((x >>> 4) & 0xf)) & 8;
        f |= (0x3c8b0 >>> ((x >>> 8) & 0xf)) & 4;
        f |= (0x1e458 >>> ((x >>> 12) & 0xf)) & 2;
        f |= (0x0d938 >>> ((x >>> 16) & 0xf)) & 1;
        return (0xEC57E80A >>> f) & 1;
    }

    public static int swapEndian(int x) {
        x = ((x >>> 8) & 0x00ff00ff) | ((x & 0x00ff00ff) << 8);
        return (x >>> 16) | (x << 16);
    }

    // ── Crypto1 ─────────────────────────────────────────

    public static State create(long key) {
        State s = new State();
        for (int i = 47; i > 0; i -= 2) {
            s.odd = (s.odd << 1) | (int) ((key >>> ((i - 1) ^ 7)) & 1);
            s.even = (s.even << 1) | (int) ((key >>> (i ^ 7)) & 1);
        }
        return s;
    }

    public static int crypto1Bit(State s, int in, int isEncrypted) {
        int ret = filter(s.odd);
        int feedin = ret & (isEncrypted != 0 ? 1 : 0);
        feedin ^= (in != 0 ? 1 : 0);
        feedin ^= LF_POLY_ODD & s.odd;
        feedin ^= LF_POLY_EVEN & s.even;
        s.even = (s.even << 1) | parity(feedin);
        int t = s.odd;
        s.odd = s.even;
        s.even = t;
        return ret;
    }

    public static int crypto1Byte(State s, int in, int isEncrypted) {
        int ret = 0;
        for (int i = 0; i < 8; ++i) {
            ret |= crypto1Bit(s, bit(in, i), isEncrypted) << i;
        }
        return ret;
    }

    public static int crypto1Word(State s, int in, int isEncrypted) {
        int ret = 0;
        for (int i = 0; i < 32; ++i) {
            ret |= crypto1Bit(s, bebit(in, i), isEncrypted) << (i ^ 24);
        }
        return ret;
    }

    public static long getLfsr(State s) {
        long lfsr = 0;
        for (int i = 23; i >= 0; --i) {
            lfsr = (lfsr << 1) | bit(s.odd, i ^ 3);
            lfsr = (lfsr << 1) | bit(s.even, i ^ 3);
        }
        return lfsr;
    }

    // ── PRNG ────────────────────────────────────────────

    public static int prngSuccessor(int x, int n) {
        x = swapEndian(x);
        while (n-- > 0) {
            x = (x >>> 1) | ((x >>> 16) ^ (x >>> 18) ^ (x >>> 19) ^ (x >>> 21)) << 31;
        }
        return swapEndian(x);
    }

    private static int[] distTable;

    private static int[] dist() {
        if (distTable == null) {
            int[] d = new int[1 << 16];
            int x = 1;
            for (int i = 1; i <= 65535; ++i) {
                d[((x & 0xff) << 8) | (x >>> 8)] = i;
                x = ((x >>> 1) | ((x ^ (x >>> 2) ^ (x >>> 3) ^ (x >>> 5)) << 15)) & 0xFFFF;
            }
            distTable = d;
        }
        return distTable;
    }

    public static int nonceDistance(int from, int to) {
        int[] d = dist();
        return (65535 + d[to >>> 16] - d[from >>> 16]) % 65535;
    }

    public static boolean validatePrngNonce(int nonce) {
        int[] d = dist();
        return ((65535 - d[nonce >>> 16] + d[nonce & 0xffff]) % 65535) == 16;
    }

    // ── rollback ────────────────────────────────────────

    public static int lfsrRollbackBit(State s, int in, int fb) {
        s.odd &= 0xffffff;
        int t = s.odd;
        s.odd = s.even;
        s.even = t;

        int out = s.even & 1;
        s.even >>>= 1;
        out ^= LF_POLY_EVEN & s.even;
        out ^= LF_POLY_ODD & s.odd;
        out ^= (in != 0 ? 1 : 0);
        int ret = filter(s.odd);
        out ^= ret & (fb != 0 ? 1 : 0);

        s.even |= parity(out) << 23;
        return ret;
    }

    public static int lfsrRollbackByte(State s, int in, int fb) {
        int ret = 0;
        for (int i = 7; i >= 0; --i) {
            ret |= lfsrRollbackBit(s, bit(in, i), fb) << i;
        }
        return ret;
    }

    public static int lfsrRollbackWord(State s, int in, int fb) {
        int ret = 0;
        for (int i = 31; i >= 0; --i) {
            ret |= lfsrRollbackBit(s, bebit(in, i), fb) << (i ^ 24);
        }
        return ret;
    }

    // ── lfsr_recovery32 ─────────────────────────────────

    private static void updateContribution(int[] tbl, int idx, int mask1, int mask2) {
        int item = tbl[idx];
        int p = item >>> 25;
        p = (p << 1) | parity(item & mask1);
        p = (p << 1) | parity(item & mask2);
        tbl[idx] = (p << 24) | (item & 0xffffff);
    }

    private static int extendTable(int[] tbl, int head, int tail, int bit, int m1, int m2, int in) {
        in <<= 24;
        int i = head;
        tbl[i] <<= 1;
        while (i <= tail) {
            int v = tbl[i];
            int f0 = filter(v);
            int f1 = filter(v | 1);
            if ((f0 ^ f1) != 0) {
                tbl[i] = v | (f0 ^ bit);
                updateContribution(tbl, i, m1, m2);
                tbl[i] ^= in;
            } else if (f0 == bit) {
                tail++;
                i++;
                tbl[tail] = tbl[i];
                tbl[i] = tbl[i - 1] | 1;
                updateContribution(tbl, i - 1, m1, m2);
                tbl[i - 1] ^= in;
                updateContribution(tbl, i, m1, m2);
                tbl[i] ^= in;
            } else {
                tbl[i] = tbl[tail];
                tail--;
                i--;
            }
            i++;
            if (i <= tail) tbl[i] <<= 1;
        }
        return tail;
    }

    private static int extendTableSimple(int[] tbl, int head, int tail, int bit) {
        int i = head;
        tbl[i] <<= 1;
        while (i <= tail) {
            int v = tbl[i];
            int f0 = filter(v);
            int f1 = filter(v | 1);
            if ((f0 ^ f1) != 0) {
                tbl[i] = v | (f0 ^ bit);
            } else if (f0 == bit) {
                tail++;
                i++;
                tbl[tail] = tbl[i];
                tbl[i] = tbl[i - 1] | 1;
            } else {
                tbl[i] = tbl[tail];
                tail--;
                i--;
            }
            i++;
            if (i <= tail) tbl[i] <<= 1;
        }
        return tail;
    }

    private static void qsort(int[] a, int lo, int hi) {
        if (lo >= hi) return;
        int pivot = a[lo + ((hi - lo) >> 1)];
        int i = lo, j = hi;
        while (i <= j) {
            while (Integer.compareUnsigned(a[i], pivot) < 0) i++;
            while (Integer.compareUnsigned(a[j], pivot) > 0) j--;
            if (i <= j) {
                int t = a[i];
                a[i] = a[j];
                a[j] = t;
                i++;
                j--;
            }
        }
        if (lo < j) qsort(a, lo, j);
        if (i < hi) qsort(a, i, hi);
    }

    /** 回傳第一個 >= (val & 0xff000000) 的索引（C 的 binsearch） */
    private static int binsearch(int[] a, int head, int tail) {
        int val = a[tail] & 0xff000000;
        int start = head, stop = tail;
        while (start != stop) {
            int mid = (stop - start) >>> 1;
            if (Integer.compareUnsigned(a[start + mid], val) > 0) stop = start + mid;
            else start += mid + 1;
        }
        return start;
    }

    private static final class Out {
        int[] odd = new int[1 << 18];
        int[] even = new int[1 << 18];
        int n = 0;

        void add(int o, int e) {
            if (n >= odd.length) {
                int[] no = new int[odd.length * 2];
                int[] ne = new int[even.length * 2];
                System.arraycopy(odd, 0, no, 0, n);
                System.arraycopy(even, 0, ne, 0, n);
                odd = no;
                even = ne;
            }
            odd[n] = o;
            even[n] = e;
            n++;
        }
    }

    private static void recover(int[] ot, int oHead, int oTail, int oks,
                                int[] et, int eHead, int eTail, int eks,
                                int rem, Out sl, int in) {
        if (rem == -1) {
            for (int e = eHead; e <= eTail; ++e) {
                et[e] = (et[e] << 1) ^ parity(et[e] & LF_POLY_EVEN) ^ ((in & 4) != 0 ? 1 : 0);
                for (int o = oHead; o <= oTail; ++o) {
                    sl.add(et[e] ^ parity(ot[o] & LF_POLY_ODD), ot[o]);
                }
            }
            return;
        }

        for (int i = 0; i < 4 && rem-- > 0; i++) {
            oks >>>= 1;
            oTail = extendTable(ot, oHead, oTail, oks & 1, (LF_POLY_EVEN << 1) | 1, LF_POLY_ODD << 1, 0);
            if (oHead > oTail) return;

            eks >>>= 1;
            in >>>= 2;
            eTail = extendTable(et, eHead, eTail, eks & 1, LF_POLY_ODD, (LF_POLY_EVEN << 1) | 1, in & 3);
            if (eHead > eTail) return;
        }

        qsort(ot, oHead, oTail);
        qsort(et, eHead, eTail);

        while (oTail >= oHead && eTail >= eHead) {
            if (((ot[oTail] ^ et[eTail]) >>> 24) == 0) {
                int o = oTail;
                int e = eTail;
                oTail = binsearch(ot, oHead, o) - 1;
                eTail = binsearch(et, eHead, e) - 1;
                recover(ot, oTail + 1, o, oks, et, eTail + 1, e, eks, rem, sl, in);
            } else if (Integer.compareUnsigned(ot[oTail], et[eTail]) > 0) {
                oTail = binsearch(ot, oHead, oTail) - 1;
            } else {
                eTail = binsearch(et, eHead, eTail) - 1;
            }
        }
    }

    // 重用緩衝區（避免每次 lfsrRecovery32 都配置 2 × 8MB）
    private static int[] scratchOdd;
    private static int[] scratchEven;

    // ── lfsr_recovery64（darkside / 64-bit keystream 用）────

    private static final int[] S1 = {0x62141, 0x310A0, 0x18850, 0x0C428, 0x06214,
            0x0310A, 0x85E30, 0xC69AD, 0x634D6, 0xB5CDE, 0xDE8DA, 0x6F46D, 0xB3C83,
            0x59E41, 0xA8995, 0xD027F, 0x6813F, 0x3409F, 0x9E6FA};
    private static final int[] S2 = {0x3A557B00, 0x5D2ABD80, 0x2E955EC0, 0x174AAF60,
            0x0BA557B0, 0x05D2ABD8, 0x0449DE68, 0x048464B0, 0x42423258, 0x278192A8,
            0x156042D0, 0x0AB02168, 0x43F89B30, 0x61FC4D98, 0x765EAD48, 0x7D8FDD20,
            0x7EC7EE90, 0x7F63F748, 0x79117020};
    private static final int[] T1 = {
            0x4F37D, 0x279BE, 0x97A6A, 0x4BD35, 0x25E9A, 0x12F4D, 0x097A6, 0x80D66,
            0xC4006, 0x62003, 0xB56B4, 0x5AB5A, 0xA9318, 0xD0F39, 0x6879C, 0xB057B,
            0x582BD, 0x2C15E, 0x160AF, 0x8F6E2, 0xC3DC4, 0xE5857, 0x72C2B, 0x39615,
            0x98DBF, 0xC806A, 0xE0680, 0x70340, 0x381A0, 0x98665, 0x4C332, 0xA272C};
    private static final int[] T2 = {0x3C88B810, 0x5E445C08, 0x2982A580, 0x14C152C0,
            0x4A60A960, 0x253054B0, 0x52982A58, 0x2FEC9EA8, 0x1156C4D0, 0x08AB6268,
            0x42F53AB0, 0x217A9D58, 0x161DC528, 0x0DAE6910, 0x46D73488, 0x25CB11C0,
            0x52E588E0, 0x6972C470, 0x34B96238, 0x5CFC3A98, 0x28DE96C8, 0x12CFC0E0,
            0x4967E070, 0x64B3F038, 0x74F97398, 0x7CDC3248, 0x38CE92A0, 0x1C674950,
            0x0E33A4A8, 0x01B959D0, 0x40DCACE8, 0x26CEDDF0};
    private static final int[] C1 = {0x846B5, 0x4235A, 0x211AD};
    private static final int[] C2 = {0x1A822E0, 0x21A822E0, 0x21A822E0};

    /**
     * 從 64-bit keystream（ks2, ks3）還原可能的 Crypto1 狀態。
     * 回傳扁平陣列 [odd0, even0, odd1, even1, ...]。
     */
    public static synchronized int[] lfsrRecovery64(int ks2, int ks3) {
        int[] oks = new int[32];
        int[] eks = new int[32];
        int[] hi = new int[32];
        int low = 0, win = 0;
        int[] table = new int[1 << 16];
        Out out = new Out();

        for (int i = 30; i >= 0; i -= 2) {
            oks[i >> 1] = bit(ks2, i ^ 24);
            oks[16 + (i >> 1)] = bit(ks3, i ^ 24);
        }
        for (int i = 31; i >= 0; i -= 2) {
            eks[i >> 1] = bit(ks2, i ^ 24);
            eks[16 + (i >> 1)] = bit(ks3, i ^ 24);
        }

        for (int i = 0xfffff; i >= 0; --i) {
            if (filter(i) != oks[0]) continue;

            int tail = 0;
            table[0] = i;
            for (int j = 1; tail >= 0 && j < 29; ++j) {
                tail = extendTableSimple(table, 0, tail, oks[j]);
            }
            if (tail < 0) continue;

            for (int j = 0; j < 19; ++j) low = (low << 1) | parity(i & S1[j]);
            for (int j = 0; j < 32; ++j) hi[j] = parity(i & T1[j]);

            for (; tail >= 0; --tail) {
                boolean skip = false;
                for (int j = 0; j < 3; ++j) {
                    table[tail] = table[tail] << 1;
                    table[tail] |= parity((i & C1[j]) ^ (table[tail] & C2[j]));
                    if (filter(table[tail]) != oks[29 + j]) { skip = true; break; }
                }
                if (skip) continue;

                for (int j = 0; j < 19; ++j) win = (win << 1) | parity(table[tail] & S2[j]);
                win ^= low;

                for (int j = 0; j < 32; ++j) {
                    win = (win << 1) ^ hi[j] ^ parity(table[tail] & T2[j]);
                    if (filter(win) != eks[j]) { skip = true; break; }
                }
                if (skip) continue;

                table[tail] = (table[tail] << 1) | parity(LF_POLY_EVEN & table[tail]);
                out.add(table[tail] ^ parity(LF_POLY_ODD & win), win);
            }
        }

        int[] res = new int[out.n * 2];
        for (int i = 0; i < out.n; i++) {
            res[i * 2] = out.odd[i];
            res[i * 2 + 1] = out.even[i];
        }
        return res;
    }

    // ── darkside：lfsr_prefix_ks / check_pfx_parity / lfsr_common_prefix ──

    private static final int[][] FASTFWD = {
            {0, 0x4BC53, 0xECB1, 0x450E2, 0x25E29, 0x6E27A, 0x2B298, 0x60ECB},
            {0, 0x1D962, 0x4BC53, 0x56531, 0xECB1, 0x135D3, 0x450E2, 0x58980}
    };

    /** 回傳候選前綴（21-bit）列表，結尾為 -1（0xFFFFFFFF） */
    public static int[] lfsrPrefixKs(int[] ks, int isOdd) {
        int size = (1 << 21) - 1;
        int[] cand = new int[1 << 21];
        for (int i = 0; i <= size; ++i) cand[i] = i;

        for (int c = 0; c < 8; ++c) {
            for (int i = 0; i <= size; ++i) {
                int entry = cand[i] ^ FASTFWD[isOdd][c];
                if (filter(entry >>> 1) != bit(ks[c], isOdd)
                        || filter(entry) != bit(ks[c], isOdd + 2)) {
                    cand[i--] = cand[size--];
                }
            }
        }
        cand[size + 1] = -1;
        int[] res = new int[size + 2];
        System.arraycopy(cand, 0, res, 0, size + 2);
        return res;
    }

    private static boolean checkPfxParity(int prefix, int rresp, int[][] par,
                                          int odd, int even, int[] out) {
        int good = 1;
        State sl = new State();
        for (int c = 0; good != 0 && c < 8; ++c) {
            sl.odd = odd ^ FASTFWD[1][c];
            sl.even = even ^ FASTFWD[0][c];
            lfsrRollbackBit(sl, 0, 0);
            lfsrRollbackBit(sl, 0, 0);
            int ks3 = lfsrRollbackBit(sl, 0, 0);
            int ks2 = lfsrRollbackWord(sl, 0, 0);
            int ks1 = lfsrRollbackWord(sl, prefix | (c << 5), 1);
            int nr = ks1 ^ (prefix | (c << 5));
            int rr = ks2 ^ rresp;
            good &= parity(nr & 0x000000ff) ^ par[c][3] ^ bit(ks2, 24);
            good &= parity(rr & 0xff000000) ^ par[c][4] ^ bit(ks2, 16);
            good &= parity(rr & 0x00ff0000) ^ par[c][5] ^ bit(ks2, 8);
            good &= parity(rr & 0x0000ff00) ^ par[c][6] ^ bit(ks2, 0);
            good &= parity(rr & 0x000000ff) ^ par[c][7] ^ ks3;
        }
        if (good != 0) {
            out[0] = sl.odd;
            out[1] = sl.even;
        }
        return good != 0;
    }

    /**
     * Darkside（common prefix）攻擊：給 8 個 NACK keystream（ks[8]）與 parity（par[8][8]）。
     * 回傳扁平陣列 [odd0, even0, ...]（候選 Crypto1 狀態，已餵入 tag nonce）。
     */
    public static synchronized int[] lfsrCommonPrefix(int pfx, int rr, int[] ks, int[][] par) {
        int[] odd = lfsrPrefixKs(ks, 1);
        int[] even = lfsrPrefixKs(ks, 0);
        Out out = new Out();
        int[] tmp = new int[2];

        for (int oi = 0; oi < odd.length && odd[oi] != -1; oi++) {
            for (int ei = 0; ei < even.length && even[ei] != -1; ei++) {
                for (int top = 0; top < 64; top++) {
                    odd[oi] += 1 << 21;
                    even[ei] += ((top & 7) == 0 ? 2 : 1) << 21;
                    if (checkPfxParity(pfx, rr, par, odd[oi], even[ei], tmp)) {
                        out.add(tmp[0], tmp[1]);
                    }
                }
            }
        }

        int[] res = new int[out.n * 2];
        for (int i = 0; i < out.n; i++) {
            res[i * 2] = out.odd[i];
            res[i * 2 + 1] = out.even[i];
        }
        return res;
    }

    /**
     * 從 32-bit keystream（ks2）與已知輸入（in，通常是 Nt ^ uid）還原可能的 Crypto1 狀態。
     * 回傳扁平陣列 [odd0, even0, odd1, even1, ...]。
     */
    public static synchronized int[] lfsrRecovery32(int ks2, int in) {
        int oks = 0, eks = 0;
        for (int i = 31; i >= 0; i -= 2) oks = (oks << 1) | bebit(ks2, i);
        for (int i = 30; i >= 0; i -= 2) eks = (eks << 1) | bebit(ks2, i);

        if (scratchOdd == null) {
            scratchOdd = new int[1 << 21];
            scratchEven = new int[1 << 21];
        }
        int[] ot = scratchOdd;
        int[] et = scratchEven;
        int oTail = -1, eTail = -1;

        for (int i = 1 << 20; i >= 0; --i) {
            if (filter(i) == (oks & 1)) ot[++oTail] = i;
            if (filter(i) == (eks & 1)) et[++eTail] = i;
        }

        for (int i = 0; i < 4; i++) {
            oks >>>= 1;
            oTail = extendTableSimple(ot, 0, oTail, oks & 1);
            eks >>>= 1;
            eTail = extendTableSimple(et, 0, eTail, eks & 1);
        }

        in = ((in >>> 16) & 0xff) | (in << 16) | (in & 0xff00);

        Out out = new Out();
        recover(ot, 0, oTail, oks, et, 0, eTail, eks, 11, out, in << 1);

        int[] res = new int[out.n * 2];
        for (int i = 0; i < out.n; i++) {
            res[i * 2] = out.odd[i];
            res[i * 2 + 1] = out.even[i];
        }
        return res;
    }
}
