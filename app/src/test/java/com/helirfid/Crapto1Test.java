package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

/**
 * Crapto1 移植的已知向量測試。
 * 向量來源：C 版 crapto1.c / crypto1.c（nfc-tools/mfoc）用 gcc 編譯後實際跑出的輸出。
 */
public class Crapto1Test {

    private static final long KEY_FF = 0xFFFFFFFFFFFFL;
    private static final long KEY_A0 = 0xA0A1A2A3A4A5L;
    private static final long KEY_00 = 0x000000000000L;
    private static final long KEY_12 = 0x123456789ABCL;

    @Test
    public void createKey() {
        Crapto1.State s = Crapto1.create(KEY_FF);
        assertEquals(0x00ffffff, s.odd);
        assertEquals(0x00ffffff, s.even);

        s = Crapto1.create(KEY_A0);
        assertEquals(0x0033bb33, s.odd);
        assertEquals(0x0008084c, s.even);

        s = Crapto1.create(KEY_00);
        assertEquals(0x00000000, s.odd);
        assertEquals(0x00000000, s.even);

        s = Crapto1.create(KEY_12);
        assertEquals(0x008286d7, s.odd);
        assertEquals(0x00267326, s.even);
    }

    @Test
    public void crypto1Word() {
        Crapto1.State s = Crapto1.create(KEY_FF);
        assertEquals(0xff3fe936, Crapto1.crypto1Word(s, 0, 0));
        assertEquals(0xffff373b, s.odd);
        assertEquals(0xffff0c17, s.even);
        assertEquals(0x5b996c07, Crapto1.crypto1Word(s, 0x12345678, 1));

        s = Crapto1.create(KEY_A0);
        assertEquals(0x70fdea9d, Crapto1.crypto1Word(s, 0, 0));
        assertEquals(0xdde99512, Crapto1.crypto1Word(s, 0x12345678, 1));

        s = Crapto1.create(KEY_00);
        assertEquals(0x00000000, Crapto1.crypto1Word(s, 0, 0));
        assertEquals(0x100f1240, Crapto1.crypto1Word(s, 0x12345678, 1));

        s = Crapto1.create(KEY_12);
        assertEquals(0xe2ce88b5, Crapto1.crypto1Word(s, 0, 0));
        assertEquals(0x0ab4bcfc, Crapto1.crypto1Word(s, 0x12345678, 1));
    }

    @Test
    public void getLfsr() {
        Crapto1.State s = Crapto1.create(KEY_FF);
        Crapto1.crypto1Word(s, 0, 0);
        Crapto1.crypto1Word(s, 0x12345678, 1);
        assertEquals(0xe0f6e22c3693L, Crapto1.getLfsr(s));

        s = Crapto1.create(KEY_A0);
        Crapto1.crypto1Word(s, 0, 0);
        Crapto1.crypto1Word(s, 0x12345678, 1);
        assertEquals(0x7b44ce816b43L, Crapto1.getLfsr(s));

        s = Crapto1.create(KEY_00);
        Crapto1.crypto1Word(s, 0x12345678, 1);
        assertEquals(0x0000c2f69921L, Crapto1.getLfsr(s));

        s = Crapto1.create(KEY_12);
        Crapto1.crypto1Word(s, 0, 0);
        Crapto1.crypto1Word(s, 0x12345678, 1);
        assertEquals(0x0fffec725a33L, Crapto1.getLfsr(s));
    }

    @Test
    public void prngSuccessor() {
        assertEquals(0x56788b92, Crapto1.prngSuccessor(0x12345678, 16));
        assertEquals(0x8b92ec40, Crapto1.prngSuccessor(0x12345678, 32));
        assertEquals(0x12345678, Crapto1.prngSuccessor(0x12345678, 0));
    }

    @Test
    public void nonceDistanceAndValidate() {
        int prng = Crapto1.prngSuccessor(0x12345678, 16);
        assertEquals(18610, Crapto1.nonceDistance(0x12345678, prng));
        assertFalse(Crapto1.validatePrngNonce(0x12345678));
    }

    @Test
    public void lfsrRecovery32KnownVectors() {
        checkRecovery(0x12345678, 0x00000000,
                new int[]{0xbf7fa8a9, 0xdfe30a38, 0x0bbb4f3b, 0x85e576c6,
                        0x93cd62f8, 0x4982a024, 0x49faf6fe, 0x24e576cb,
                        0xc38556d8, 0xe192ac8b, 0xb9c16efe, 0xdc114682,
                        0xc1ef9126, 0x602aac8d, 0x9a8f015c, 0xcd82a03f});
        checkRecovery(0xdeadbeef, 0x12345678,
                new int[]{0x52eeab99, 0xa98767d5, 0xa7dfa1c2, 0x53db97f8,
                        0x33dfa1d1, 0x193e3fca, 0x27eadb9c, 0x133e3fc9,
                        0x15dfa1da, 0x0a8767d9, 0xf38b5390, 0xf994c0ea,
                        0xd58b539a, 0xea73e7cc, 0x4c04a09a, 0xa6a4d2ca});
        checkRecovery(0x00000000, 0xaabbccdd,
                new int[]{0xf6ba444e, 0xfbc80880, 0x44ba4456, 0xa264420f,
                        0x02a89084, 0x81a1114e, 0xcf222209, 0x6790110a,
                        0x960b5a03, 0x4b5a1ef4, 0x8742d0c8, 0x435a1ef6,
                        0x51488542, 0x28a11141, 0x020b5a11, 0x01644203});
        checkRecovery(0xffffffff, 0x65535d7e,
                new int[]{0xf93ebff5, 0xfc27fdff, 0xf93ebff4, 0xfcf73f0f,
                        0xf13ebff1, 0xf84ffbfd, 0xd53ebff9, 0xea9ff7f8,
                        0x653ebfe3, 0xb2ccee5c, 0x433ebfe8, 0xa13feff2,
                        0xef4f23ea, 0x7727fdf5, 0xef4f23eb, 0x77f73f05});
    }

    private static void checkRecovery(int ks, int in, int[] expectPairs) {
        int[] states = Crapto1.lfsrRecovery32(ks, in);
        int n = states.length / 2;
        assertEquals("候選數量應遠大於 8", true, n >= 8);
        for (int i = 0; i < expectPairs.length / 2; i++) {
            assertEquals("odd[" + i + "] ks=" + Integer.toHexString(ks), expectPairs[i * 2], states[i * 2]);
            assertEquals("even[" + i + "] ks=" + Integer.toHexString(ks), expectPairs[i * 2 + 1], states[i * 2 + 1]);
        }
    }

    @Test
    public void rollbackWord() {
        Crapto1.State s = Crapto1.create(KEY_A0);
        Crapto1.crypto1Word(s, 0x11223344, 0);
        int back = Crapto1.lfsrRollbackWord(s, 0x11223344, 0);
        assertEquals(0x5a93da69, back);
        assertEquals(0x0033bb33, s.odd);
        assertEquals(0x0008084c, s.even);
    }

    @Test
    public void lfsrRecovery64KnownVectors() {
        int[] st = Crapto1.lfsrRecovery64(0x91cf57d3, 0x4c07b924);
        assertEquals(true, st.length >= 2);
        assertEquals(0x6d382d6c, st[0]);
        assertEquals(0xc9b0e4a4, st[1]);

        st = Crapto1.lfsrRecovery64(0x86edc818, 0x1554459d);
        assertEquals(true, st.length >= 2);
        assertEquals(0x901caf33, st[0]);
        assertEquals(0xd3008ba3, st[1]);
    }

    @Test
    public void lfsrCommonPrefixKnownVector() {
        int[] ks = {0x04, 0x08, 0x0f, 0x05, 0x07, 0x01, 0x07, 0x02};
        int[] rows = {0x01, 0x12, 0x13, 0x0f, 0x14, 0x0a, 0x01, 0x13};
        int[][] par = new int[8][8];
        for (int c = 0; c < 8; c++) {
            for (int j = 0; j < 8; j++) par[c][j] = (rows[c] >>> (7 - j)) & 1;
        }
        int[] st = Crapto1.lfsrCommonPrefix(0x12345600, 0x87654321, ks, par);
        assertEquals(true, st.length >= 2);
        assertEquals(0x00f19ca5, st[0]);
        assertEquals(0x00670b04, st[1]);
    }
}
