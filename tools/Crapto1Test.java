package com.helirfid;

/** PC 測試：比對 C 版 crapto1 的輸出（tools/Crapto1Test.java） */
public class Crapto1Test {

    static String hx(int v) {
        return String.format("%08x", v);
    }

    public static void main(String[] args) {
        long[] keys = {0xFFFFFFFFFFFFL, 0xA0A1A2A3A4A5L, 0x000000000000L, 0x123456789ABCL};
        for (long k : keys) {
            Crapto1.State s = Crapto1.create(k);
            System.out.printf("create %012x -> odd=%08x even=%08x%n", k, s.odd, s.even);
            int w0 = Crapto1.crypto1Word(s, 0, 0);
            System.out.printf("  crypto1_word(0,0)=%08x  odd=%08x even=%08x%n", w0, s.odd, s.even);
            int w1 = Crapto1.crypto1Word(s, 0x12345678, 1);
            System.out.printf("  crypto1_word(12345678,1)=%08x  odd=%08x even=%08x%n", w1, s.odd, s.even);
            System.out.printf("  get_lfsr=%012x%n", Crapto1.getLfsr(s));
        }

        int prng = Crapto1.prngSuccessor(0x12345678, 16);
        System.out.printf("prng_successor(12345678,16)=%08x%n", prng);
        System.out.printf("prng_successor(12345678,32)=%08x%n", Crapto1.prngSuccessor(0x12345678, 32));
        System.out.printf("nonce_distance(12345678,prng)=%d%n", Crapto1.nonceDistance(0x12345678, prng));
        System.out.printf("validate_prng_nonce(12345678)=%d%n", Crapto1.validatePrngNonce(0x12345678) ? 1 : 0);

        int[] kss = {0x12345678, 0xDEADBEEF, 0x00000000, 0xFFFFFFFF};
        int[] ins = {0x00000000, 0x12345678, 0xAABBCCDD, 0x65535D7E};
        for (int i = 0; i < 4; i++) {
            int[] st = Crapto1.lfsrRecovery32(kss[i], ins[i]);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("recover32(ks=%08x,in=%08x):", kss[i], ins[i]));
            for (int j = 0; j < Math.min(8, st.length / 2); j++) {
                sb.append(String.format(" (%08x,%08x)", st[j * 2], st[j * 2 + 1]));
            }
            System.out.println(sb + "  [n=" + (st.length / 2) + "]");
        }

        Crapto1.State s = Crapto1.create(0xA0A1A2A3A4A5L);
        Crapto1.crypto1Word(s, 0x11223344, 0);
        int back = Crapto1.lfsrRollbackWord(s, 0x11223344, 0);
        System.out.printf("rollback_word(11223344,0)=%08x odd=%08x even=%08x%n", back, s.odd, s.even);
    }
}
