package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** DarksideCore 離線測試（不碰 Android，用已知 ks/par 樣本走狀態機） */
public class DarksideAttackTest {

    private static int[][] parFromRows(int[] rows) {
        int[][] par = new int[8][8];
        for (int c = 0; c < 8; c++) {
            for (int j = 0; j < 8; j++) par[c][j] = (rows[c] >>> (7 - j)) & 1;
        }
        return par;
    }

    @Test
    public void candidatesFromSamples() {
        int[] ks = {0x04, 0x08, 0x0f, 0x05, 0x07, 0x01, 0x07, 0x02};
        int[][] par = parFromRows(new int[]{0x01, 0x02, 0x03, 0x0f, 0x14, 0x1a, 0x11, 0x13});

        int[] states = DarksideCore.candidates(0x12345678, 0x87654321, ks, par);
        assertEquals("應有 1 個候選狀態", 2, states.length);
        assertEquals(0x0066c8a5, states[0]);
        assertEquals(0x009ad904, states[1]);

        // 同一組樣本重跑要一樣（狀態機可重現）
        int[] again = DarksideCore.candidates(0x12345678, 0x87654321, ks, par);
        assertEquals(states.length, again.length);
        assertEquals(states[0], again[0]);
        assertEquals(states[1], again[1]);
    }

    @Test
    public void keysFromStatesIsDeterministic() {
        int[] ks = {0x04, 0x08, 0x0f, 0x05, 0x07, 0x01, 0x07, 0x02};
        int[][] par = parFromRows(new int[]{0x01, 0x02, 0x03, 0x0f, 0x14, 0x1a, 0x11, 0x13});
        int[] states = DarksideCore.candidates(0x12345678, 0x87654321, ks, par);

        int nt = 0x11223344;
        int uid = 0x55667788;
        String[] keys = DarksideCore.keysFromStates(states, nt, uid);
        assertEquals(1, keys.length);
        assertEquals(12, keys[0].length());
        assertTrue(keys[0].matches("[0-9A-F]{12}"));

        // 手算比對：state → rollback(nt ^ uid) → getLfsr
        Crapto1.State s = new Crapto1.State(states[0], states[1]);
        Crapto1.lfsrRollbackWord(s, nt ^ uid, 0);
        String expect = String.format("%012X", Crapto1.getLfsr(s));
        assertEquals(expect, keys[0]);

        // 重跑一致
        String[] again = DarksideCore.keysFromStates(states, nt, uid);
        assertEquals(keys[0], again[0]);
    }

    @Test
    public void packParityMatchesRows() {
        int[] rows = {0x01, 0x02, 0x03, 0x0f, 0x14, 0x1a, 0x11, 0x13};
        int[][] par = parFromRows(rows);
        int[] packed = DarksideCore.packParity(par);
        for (int i = 0; i < 8; i++) assertEquals(rows[i], packed[i]);
    }
}
