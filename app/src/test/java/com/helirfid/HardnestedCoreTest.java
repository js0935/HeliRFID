package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HardnestedCore 單元測試。
 *
 * 向量來源：C 版 crapto1.c / crypto1.c（D:\FREE\_ref\gen_hardnested3.c 用 gcc 跑出的輸出）。
 * 模型：ks = crypto1_word(create(key), nt ^ uid4, 0)；ntEnc = nt ^ ks；
 *       par bit7..bit4 = filter(state_after_byte_i) ^ parity(nt_byte_i)。
 */
public class HardnestedCoreTest {

    // 向量 1：key A0A1A2A3A4A5 / uid A0B1C2D3 / nt 11223344
    private static final String UID = "A0B1C2D3";
    private static final long KEY = 0xA0A1A2A3A4A5L;
    private static final HardnestedSample.Auth A1 =
            new HardnestedSample.Auth(0x11223344, 0x4BF5A913, 0xA0);
    private static final HardnestedSample.Auth A2 =
            new HardnestedSample.Auth(0x55667788, 0x2F1588A3, 0xF0);

    private static HardnestedSample sampleOf(HardnestedSample.Auth... auths) {
        HardnestedSample s = new HardnestedSample();
        s.uid = UID;
        s.sector = 0;
        s.block = 3;
        for (HardnestedSample.Auth a : auths) s.auths.add(a);
        return s;
    }

    @Test
    public void keystreamAndUidWord() {
        assertEquals(0x5AD79A57, HardnestedCore.keystream(A1));   // 11223344 ^ 4BF5A913
        assertEquals(0x7A73FF2B, HardnestedCore.keystream(A2));
        assertEquals(0xA0B1C2D3, HardnestedCore.uidWord("A0B1C2D3"));
        assertEquals(0xA0B1C2D3, HardnestedCore.uidWord("04A1B2C3D4E5F6A0B1C2D3"));   // 7 bytes → 取最後 4
        assertEquals(0, HardnestedCore.uidWord("A0B1"));                          // 太短
        assertEquals(0, HardnestedCore.uidWord(null));
        assertEquals("A0A1A2A3A4A5", HardnestedCore.keyHex(KEY));
        assertEquals("FFFFFFFFFFFF", HardnestedCore.keyHex(0xFFFFFFFFFFFFL));
    }

    @Test
    public void candidateRecoveryMatchesC() {
        int[] st = HardnestedCore.candidates(A1, 0xA0B1C2D3);
        assertEquals(71545 * 2, st.length);                      // C: recovered=71545
        assertEquals(0xC19394FE, st[0]);                         // C: first odd
        assertEquals(0x602D8851, st[1]);                         // C: first even
        // C: true key 在 idx 7051
        assertEquals(0xB5339512, st[7051 * 2]);
        assertEquals(0x5A4CF364, st[7051 * 2 + 1]);
    }

    @Test
    public void parityAndKeyFromTrueState() {
        int in = A1.nt ^ 0xA0B1C2D3;
        int odd = 0xB5339512, even = 0x5A4CF364;
        assertEquals(0xA0, HardnestedCore.parityBits(odd, even, in, A1.nt));   // C: truePar=A0
        assertTrue(HardnestedCore.parityMatches(odd, even, in, A1.nt, A1.par));
        assertEquals(KEY, HardnestedCore.keyFromState(odd, even, in));

        // 第二筆樣本的真狀態（C: trueOdd=9B338E50 trueEven=4D4CAF9F truePar=F0）
        int in2 = A2.nt ^ 0xA0B1C2D3;
        assertEquals(0xF0, HardnestedCore.parityBits(0x9B338E50, 0x4D4CAF9F, in2, A2.nt));
        assertEquals(KEY, HardnestedCore.keyFromState(0x9B338E50, 0x4D4CAF9F, in2));
    }

    @Test
    public void parityFilterHalvesCandidatesAndKeepsTrueKey() {
        int in = A1.nt ^ 0xA0B1C2D3;
        int[] all = HardnestedCore.candidates(A1, 0xA0B1C2D3);
        int[] filtered = HardnestedCore.filterByParity(all, in, A1.nt, A1.par);
        assertEquals(35254 * 2, filtered.length);                // C: parityOk=35254

        int found = 0;
        long foundKey = 0;
        for (int i = 0; i < filtered.length / 2; i++) {
            long k = HardnestedCore.keyFromState(filtered[i * 2], filtered[i * 2 + 1], in);
            if (k == KEY) {
                found++;
                foundKey = k;
            }
        }
        assertEquals(1, found);                                  // C: foundTrue=1
        assertEquals(KEY, foundKey);
    }

    @Test
    public void parityMismatchFiltersEverything() {
        int in = A1.nt ^ 0xA0B1C2D3;
        int[] all = HardnestedCore.candidates(A1, 0xA0B1C2D3);

        // 把 byte0 的 parity bit 翻掉（bit7）→ 應該全部被濾掉
        int badPar = A1.par ^ 0x80;
        assertEquals(0, HardnestedCore.filterByParity(all, in, A1.nt, badPar).length);

        // 翻 byte3 的 parity bit（bit4）→ 過濾結果會換成另一半（真 key 被濾掉）
        int badPar3 = A1.par ^ 0x10;
        int[] f = HardnestedCore.filterByParity(all, in, A1.nt, badPar3);
        assertEquals(all.length, f.length + 35254 * 2);           // 兩半加起來 = 全部候選（35254 / 36291）
        assertTrue(f.length / 2 > 30000);
        int found = 0;
        for (int i = 0; i < f.length / 2; i++) {
            if (HardnestedCore.keyFromState(f[i * 2], f[i * 2 + 1], in) == KEY) found++;
        }
        assertEquals(0, found);

        // 低 4 bits（保留位）不影響比對
        assertTrue(HardnestedCore.parityMatches(0xB5339512, 0x5A4CF364, in, A1.nt, 0xAF));
    }

    @Test
    public void wrongUidGivesNoTrueKey() {
        int[] st = HardnestedCore.candidates(A1, 0x11223344);     // 錯的 uid
        int in = A1.nt ^ 0x11223344;
        int[] filtered = HardnestedCore.filterByParity(st, in, A1.nt, A1.par);
        int found = 0;
        for (int i = 0; i < filtered.length / 2; i++) {
            if (HardnestedCore.keyFromState(filtered[i * 2], filtered[i * 2 + 1], in) == KEY) found++;
        }
        assertEquals(0, found);
    }

    @Test
    public void singleSampleSolve() {
        HardnestedCore.Result r = HardnestedCore.solve(sampleOf(A1));
        assertEquals(1, r.sampleCount);
        assertEquals(71545, r.recovered);
        assertEquals(35254, r.parityFiltered);
        assertTrue(r.found());
        assertTrue(r.keys.contains("A0A1A2A3A4A5"));
        // 單筆樣本：parity 後還有 3 萬多把候選 key
        assertEquals(35254, r.perSampleKeys.get(0).intValue());
        assertEquals(35254, r.keys.size());
        assertTrue(r.summary().contains("交集 key 35254"));
    }

    @Test
    public void twoSamplesIntersectToOneKey() {
        HardnestedCore.Result r = HardnestedCore.solve(sampleOf(A1, A2));
        assertEquals(2, r.sampleCount);
        assertEquals(1, r.keys.size());
        assertEquals("A0A1A2A3A4A5", r.keys.get(0));
        assertEquals(KEY, r.keyValues.get(0).longValue());
        assertEquals(35254, r.perSampleKeys.get(0).intValue());
        assertEquals(52024, r.perSampleKeys.get(1).intValue());   // C: S2 parityOk=52024
    }

    @Test
    public void samplesFromDifferentKeysIntersectEmpty() {
        // 第二筆換成不同 key 的樣本（key FFFFFFFFFFFF / uid 12345678 / nt 9ABCDEF0）
        HardnestedSample.Auth other = new HardnestedSample.Auth(0x9ABCDEF0, 0x65D31E83, 0xE0);
        HardnestedCore.Result r = HardnestedCore.solve(UID, Arrays.asList(A1, other));
        assertEquals(2, r.sampleCount);
        assertEquals(0, r.keys.size());
        assertFalse(r.found());
    }

    @Test
    public void otherKeyVectorsFromC() {
        // 向量 3：key FFFFFFFFFFFF / uid 12345678 / nt 9ABCDEF0
        HardnestedSample s3 = new HardnestedSample();
        s3.uid = "12345678";
        s3.auths.add(new HardnestedSample.Auth(0x9ABCDEF0, 0x65D31E83, 0xE0));
        HardnestedCore.Result r3 = HardnestedCore.solve(s3);
        assertEquals(66323, r3.recovered);
        assertEquals(31003, r3.parityFiltered);
        assertTrue(r3.keys.contains("FFFFFFFFFFFF"));
        assertEquals(0xEE79D028, HardnestedCore.candidates(s3.auths.get(0), 0x12345678)[0]);

        // 向量 4：key 123456789ABC / uid 04A1B2C3 / nt DEADBEEF
        HardnestedSample s4 = new HardnestedSample();
        s4.uid = "04A1B2C3";
        s4.auths.add(new HardnestedSample.Auth(0xDEADBEEF, 0x3C03963B, 0x50));
        HardnestedCore.Result r4 = HardnestedCore.solve(s4);
        assertEquals(47693, r4.recovered);
        assertEquals(27297, r4.parityFiltered);
        assertTrue(r4.keys.contains("123456789ABC"));
        assertEquals(0x3D96EA81, HardnestedCore.candidates(s4.auths.get(0), 0x04A1B2C3)[0]);
    }

    @Test
    public void emptyAndNullInputs() {
        HardnestedCore.Result r = HardnestedCore.solve((HardnestedSample) null);
        assertEquals(0, r.sampleCount);
        assertEquals(0, r.keys.size());
        assertFalse(r.found());

        r = HardnestedCore.solve("A0B1C2D3", null);
        assertEquals(0, r.sampleCount);
        assertEquals(0, r.keys.size());

        r = HardnestedCore.solve("A0B1C2D3", new ArrayList<>());
        assertEquals(0, r.sampleCount);

        assertEquals(0, HardnestedCore.keystream(null));
        assertEquals(0, HardnestedCore.candidates(null, 0).length);
        assertEquals(0, HardnestedCore.keysForAuth(null, 0, null).length);
        assertEquals(0, HardnestedCore.filterByParity(null, 0, 0, 0).length);
        assertEquals(0, HardnestedCore.filterByParity(new int[0], 0, 0, 0).length);
        assertNotNull(HardnestedCore.solve(sampleOf()).summary());   // 無樣本 → 0 筆
    }

    @Test
    public void emptySampleListSolveHasNoKeys() {
        HardnestedSample empty = sampleOf();
        HardnestedCore.Result r = HardnestedCore.solve(empty);
        assertEquals(0, r.sampleCount);
        assertFalse(r.found());
    }

    @Test
    public void solveIgnoresNullAuthEntries() {
        List<HardnestedSample.Auth> list = new ArrayList<>();
        list.add(null);
        list.add(A1);
        list.add(null);
        HardnestedCore.Result r = HardnestedCore.solve(UID, list);
        assertEquals(3, r.sampleCount);       // 記的是傳入數量
        assertTrue(r.keys.contains("A0A1A2A3A4A5"));
    }

    @Test
    public void solveWithProgressAndCancel() {
        // 進度回報：每個樣本至少一則「還原候選」＋「候選 → parity」，最後有「交集」
        final List<String> msgs = new ArrayList<>();
        HardnestedCore.Result r = HardnestedCore.solve(UID, Arrays.asList(A1, A2),
                new java.util.concurrent.atomic.AtomicBoolean(false), msgs::add);
        assertEquals(1, r.keys.size());
        assertEquals("A0A1A2A3A4A5", r.keys.get(0));
        assertFalse(r.cancelled);
        boolean hasRecover = false, hasFilter = false, hasInter = false;
        for (String m : msgs) {
            if (m.contains("還原候選狀態")) hasRecover = true;
            if (m.contains("候選") && m.contains("parity 後")) hasFilter = true;
            if (m.contains("交集")) hasInter = true;
        }
        assertTrue("應有還原候選進度：" + msgs, hasRecover);
        assertTrue("應有 parity 過濾進度：" + msgs, hasFilter);
        assertTrue("應有交集進度：" + msgs, hasInter);
        assertTrue(msgs.size() >= 4);        // 2 筆樣本 × 2 + 2 次交集

        // 事先取消 → 不跑任何樣本、沒有 key
        final List<String> msgs2 = new ArrayList<>();
        HardnestedCore.Result c = HardnestedCore.solve(UID, Arrays.asList(A1, A2),
                new java.util.concurrent.atomic.AtomicBoolean(true), msgs2::add);
        assertTrue(c.cancelled);
        assertTrue(c.keys.isEmpty());
        assertEquals(0, c.perSampleKeys.size());
        assertTrue(msgs2.isEmpty());
    }

    @Test
    public void solveWithNullCancelAndProgress() {
        HardnestedCore.Result r = HardnestedCore.solve(sampleOf(A1, A2), null, null);
        assertEquals(1, r.keys.size());
        assertFalse(r.cancelled);
        assertTrue(HardnestedCore.solve(sampleOf(), null, null).keys.isEmpty());
        assertTrue(HardnestedCore.solve((HardnestedSample) null, null, null).keys.isEmpty());
    }

    @Test
    public void parityBitsForWrongStateIsHalfCorrect() {
        // 隨便挑一個候選狀態：parity 與樣本 par 只有約一半機率相符（真過濾）
        int in = A1.nt ^ 0xA0B1C2D3;
        int[] all = HardnestedCore.candidates(A1, 0xA0B1C2D3);
        int ok = 0;
        int n = Math.min(2000, all.length / 2);
        for (int i = 0; i < n; i++) {
            if (HardnestedCore.parityMatches(all[i * 2], all[i * 2 + 1], in, A1.nt, A1.par)) ok++;
        }
        assertTrue("過濾比例應接近一半，實際 " + ok + "/" + n, ok > n * 4 / 10 && ok < n * 6 / 10);
    }
}
