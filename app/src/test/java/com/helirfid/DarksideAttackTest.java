package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** DarksideCore 與離線樣本（DarksideSample / DarksideAttack.attackOffline）測試 */
public class DarksideAttackTest {

    private static final int PFX = 0x12345600;
    private static final int RR = 0x87654321;
    private static final int[] KS = {0x04, 0x08, 0x0f, 0x05, 0x07, 0x01, 0x07, 0x02};
    private static final int[] PAR_ROWS = {0x01, 0x12, 0x13, 0x0f, 0x14, 0x0a, 0x01, 0x13};
    private static final int CAND_ODD = 0x00f19ca5;
    private static final int CAND_EVEN = 0x00670b04;

    private static int[][] parFromRows(int[] rows) {
        int[][] par = new int[8][8];
        for (int c = 0; c < 8; c++) {
            for (int j = 0; j < 8; j++) par[c][j] = (rows[c] >>> (7 - j)) & 1;
        }
        return par;
    }

    private static String sampleText() {
        return DarksideSample.MAGIC + "\n"
                + "uid=A0B1C2D3\n"
                + "sector=2\n"
                + "block=11\n"
                + "nt=11223344\n"
                + "nr=12345600\n"
                + "ar=87654321\n"
                + "ks=04080F0507010702\n"
                + "par=0112130F140A0113\n"
                + "note=unit test\n"
                + "source=mfcuk\n";
    }

    @Test
    public void candidatesFromSamples() {
        int[][] par = parFromRows(PAR_ROWS);

        int[] states = DarksideCore.candidates(PFX, RR, KS, par);
        assertEquals("應有 1 個候選狀態", 2, states.length);
        assertEquals(CAND_ODD, states[0]);
        assertEquals(CAND_EVEN, states[1]);

        // 同一組樣本重跑要一樣（狀態機可重現）
        int[] again = DarksideCore.candidates(PFX, RR, KS, par);
        assertEquals(states.length, again.length);
        assertEquals(states[0], again[0]);
        assertEquals(states[1], again[1]);
    }

    @Test
    public void keysFromStatesIsDeterministic() {
        int[][] par = parFromRows(PAR_ROWS);
        int[] states = DarksideCore.candidates(PFX, RR, KS, par);

        int nt = 0x11223344;
        int uid = 0xA0B1C2D3;
        String[] keys = DarksideCore.keysFromStates(states, nt, uid);
        assertEquals(1, keys.length);
        assertEquals(12, keys[0].length());
        assertTrue(keys[0].matches("[0-9A-F]{12}"));

        // 手算比對：state → rollback(nt ^ uid) → getLfsr
        Crapto1.State s = new Crapto1.State(states[0], states[1]);
        Crapto1.lfsrRollbackWord(s, nt ^ uid, 0);
        String expect = String.format("%012X", Crapto1.getLfsr(s));
        assertEquals(expect, keys[0]);

        String[] again = DarksideCore.keysFromStates(states, nt, uid);
        assertEquals(keys[0], again[0]);
    }

    @Test
    public void packParityMatchesRows() {
        int[][] par = parFromRows(PAR_ROWS);
        int[] packed = DarksideCore.packParity(par);
        for (int i = 0; i < 8; i++) assertEquals(PAR_ROWS[i], packed[i]);
    }

    // ── DarksideSample ─────────────────────────────────

    @Test
    public void sampleParseSerializeRoundTrip() {
        DarksideSample s = DarksideSample.parse(sampleText());
        assertEquals("A0B1C2D3", s.uid);
        assertEquals(2, s.sector);
        assertEquals(11, s.block);
        assertEquals(0x11223344, s.nt);
        assertEquals(0x12345600, s.nr);
        assertEquals(0x87654321, s.ar);
        assertEquals(PFX, s.pfx());
        assertEquals(RR, s.rr());
        assertEquals(0xA0B1C2D3, s.uidInt());
        for (int i = 0; i < 8; i++) assertEquals(KS[i], s.ks[i]);
        for (int c = 0; c < 8; c++) {
            for (int j = 0; j < 8; j++) assertEquals((PAR_ROWS[c] >>> (7 - j)) & 1, s.par[c][j]);
        }
        assertEquals("unit test", s.note);
        assertEquals("mfcuk", s.source);

        // serialize → parse 再回來要一樣
        String out = s.serialize();
        DarksideSample s2 = DarksideSample.parse(out);
        assertEquals(s.uid, s2.uid);
        assertEquals(s.sector, s2.sector);
        assertEquals(s.block, s2.block);
        assertEquals(s.nt, s2.nt);
        assertEquals(s.nr, s2.nr);
        assertEquals(s.ar, s2.ar);
        for (int i = 0; i < 8; i++) assertEquals(s.ks[i], s2.ks[i]);
        for (int c = 0; c < 8; c++) {
            for (int j = 0; j < 8; j++) assertEquals(s.par[c][j], s2.par[c][j]);
        }
        assertEquals(s.note, s2.note);
        assertEquals(s.source, s2.source);
        assertEquals(out, s2.serialize());
    }

    @Test
    public void sampleDefaultsBlockWhenMissing() {
        String t = "uid=A0B1C2D3\nsector=3\nnt=11223344\nnr=00000000\nar=00000000\nks=0000000000000000\npar=0000000000000000\n";
        DarksideSample s = DarksideSample.parse(t);
        assertEquals(3, s.sector);
        assertEquals(3 * 4 + 3, s.block);
    }

    @Test
    public void sampleValidationRejectsBadInput() {
        String[] bad = {
                "sector=0\nks=00\npar=00\n",                                  // 缺 uid
                "uid=ZZ\nsector=0\nks=04080F0507010702\npar=0112130F140A0113\n", // uid 太短
                "uid=A0B1C2D3\nsector=0\npar=0112130F140A0113\n",             // 缺 ks
                "uid=A0B1C2D3\nsector=0\nks=0408\npar=0112130F140A0113\n",    // ks 長度錯
                "uid=A0B1C2D3\nsector=0\nks=04080F0507010702\npar=0102\n",    // par 長度錯
                "uid=A0B1C2D3\nsector=-1\nks=04080F0507010702\npar=0112130F140A0113\n", // sector 負
                "not a key value line\n",
        };
        for (String t : bad) {
            try {
                DarksideSample.parse(t);
                fail("應丟出 IllegalArgumentException：" + t);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }

    // ── attackOffline（無卡片：只跑狀態機） ──────────────

    @Test
    public void attackOfflineWithoutCardRunsStateMachine() {
        DarksideSample s = DarksideSample.parse(sampleText());
        DarksideAttack.Result r = DarksideAttack.attackOffline(s, null, true, null, null);
        assertEquals("NO_CARD", r.code);
        assertEquals(2, r.targetSector);
        assertTrue(r.message.contains("候選 1 把"));

        int[] states = DarksideCore.candidates(s.pfx(), s.rr(), s.ks, s.par);
        String expectKey = DarksideCore.keysFromStates(states, s.nt, s.uidInt())[0];
        assertTrue("訊息應含候選金鑰 " + expectKey + "，實際：" + r.message, r.message.contains(expectKey));
    }

    @Test
    public void attackOfflineCancelled() {
        DarksideSample s = DarksideSample.parse(sampleText());
        java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean(true);
        DarksideAttack.Result r = DarksideAttack.attackOffline(s, null, true, cancel, null);
        // 沒卡片時在還原階段就回 NO_CARD（取消旗標在候選驗證階段才檢查）
        assertEquals("NO_CARD", r.code);
    }

    @Test
    public void attackOfflineBadSample() {
        DarksideAttack.Result r = DarksideAttack.attackOffline(null, null, true, null, null);
        assertEquals("BAD_SAMPLE", r.code);
    }
}

