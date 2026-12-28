package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/** 方向 AG：APDU 規則命中統計（ApduRuleStats）單元測試 */
public class ApduRuleStatsTest {

    private static Map<String,Integer> map(String... kv) {
        Map<String,Integer> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(kv[i], kv[i + 1] == null ? null : Integer.valueOf(kv[i + 1]));
        }
        return m;
    }

    // ── bump ──────────────────────────────────────────

    @Test
    public void bumpAddsNewKeyWithCountOne() {
        Map<String,Integer> out = ApduRuleStats.bump(null, "00A40400", 10);
        assertEquals(1, out.size());
        assertEquals(Integer.valueOf(1), out.get("00A40400"));
        assertTrue(out instanceof LinkedHashMap);
    }

    @Test
    public void bumpIncrementsExistingKey() {
        Map<String,Integer> m1 = ApduRuleStats.bump(null, "00A40400", 10);
        Map<String,Integer> m2 = ApduRuleStats.bump(m1, "00A40400", 10);
        assertEquals(Integer.valueOf(2), m2.get("00A40400"));
        Map<String,Integer> m3 = ApduRuleStats.bump(m2, "00CA9F7F", 10);
        assertEquals(Integer.valueOf(2), m3.get("00A40400"));
        assertEquals(Integer.valueOf(1), m3.get("00CA9F7F"));
        assertEquals(2, m3.size());
    }

    @Test
    public void bumpNormalizesPrefix() {
        Map<String,Integer> out = ApduRuleStats.bump(null, " 00 a4:04\t00 ", 10);
        assertEquals(1, out.size());
        assertEquals(Integer.valueOf(1), out.get("00A40400"));
        assertNull(out.get(" 00 a4:04\t00 "));
        // 已存在（正規化後相同）→ +1
        Map<String,Integer> next = ApduRuleStats.bump(out, "00a4:04 00", 10);
        assertEquals(1, next.size());
        assertEquals(Integer.valueOf(2), next.get("00A40400"));
    }

    @Test
    public void bumpDoesNotMutateInputMap() {
        Map<String,Integer> existing = map("00A40400", "2");
        Map<String,Integer> out = ApduRuleStats.bump(existing, "00A40400", 10);
        assertNotSame(existing, out);
        assertEquals(1, existing.size());
        assertEquals(Integer.valueOf(2), existing.get("00A40400"));
        assertEquals(Integer.valueOf(3), out.get("00A40400"));

        Map<String,Integer> out2 = ApduRuleStats.bump(existing, "00CA9F7F", 10);
        assertEquals(1, existing.size());
        assertNull(existing.get("00CA9F7F"));
        assertEquals(2, out2.size());
    }

    @Test
    public void bumpInvalidPrefixReturnsUnchangedCopy() {
        Map<String,Integer> existing = map("00A40400", "2", "00CA9F7F", "1");
        for (String bad : Arrays.asList(null, "", "   ", "ZZ", "00G1", "=", "00-A4")) {
            Map<String,Integer> out = ApduRuleStats.bump(existing, bad, 10);
            assertNotSame(existing, out);
            assertEquals(existing, out);
            assertEquals(2, out.size());
            assertNull(out.get(bad));
        }
        assertTrue(ApduRuleStats.bump(null, null, 10).isEmpty());
        assertTrue(ApduRuleStats.bump(null, "XYZ", 10).isEmpty());
    }

    @Test
    public void bumpEvictsLeastHitWhenOverMaxRules() {
        Map<String,Integer> m = map("00A40400", "1", "00CA9F7F", "2");
        Map<String,Integer> out = ApduRuleStats.bump(m, "00B00000", 2);
        assertEquals(2, out.size());
        assertNull(out.get("00A40400"));
        assertEquals(Integer.valueOf(2), out.get("00CA9F7F"));
        assertEquals(Integer.valueOf(1), out.get("00B00000"));
    }

    @Test
    public void bumpTieEvictsEarliestAdded() {
        Map<String,Integer> m = map("00A40400", "1", "00CA9F7F", "1");
        Map<String,Integer> out = ApduRuleStats.bump(m, "00B00000", 2);
        assertEquals(2, out.size());
        assertNull(out.get("00A40400"));
        assertEquals(Integer.valueOf(1), out.get("00CA9F7F"));
        assertEquals(Integer.valueOf(1), out.get("00B00000"));
        // 迭代順序：較早加入者在前
        assertEquals(Arrays.asList("00CA9F7F", "00B00000"),
                Arrays.asList(out.keySet().toArray(new String[0])));
    }

    @Test
    public void bumpExistingIncrementDoesNotEvict() {
        Map<String,Integer> m = map("00CA9F7F", "1", "00B00000", "1");
        Map<String,Integer> out = ApduRuleStats.bump(m, "00B00000", 2);
        assertEquals(2, out.size());
        assertEquals(Integer.valueOf(1), out.get("00CA9F7F"));
        assertEquals(Integer.valueOf(2), out.get("00B00000"));
        // 即使傳入 map 已超過 maxRules，既有 key 遞增也不觸發淘汰
        Map<String,Integer> over = map("00A40400", "1", "00B00000", "1", "00CA9F7F", "1");
        Map<String,Integer> out2 = ApduRuleStats.bump(over, "00A40400", 2);
        assertEquals(3, out2.size());
        assertEquals(Integer.valueOf(2), out2.get("00A40400"));
    }

    @Test
    public void bumpNonPositiveMaxRulesMeansNoLimit() {
        Map<String,Integer> m = null;
        for (int i = 0; i < 6; i++) {
            String p = String.format("00%02X", i);
            m = ApduRuleStats.bump(m, p, 0);
        }
        assertEquals(6, m.size());
        Map<String,Integer> m2 = ApduRuleStats.bump(m, "00FF", -3);
        assertEquals(7, m2.size());
        assertEquals(Integer.valueOf(1), m2.get("00FF"));
    }

    @Test
    public void bumpNullValueTreatedAsZero() {
        Map<String,Integer> m = map("00A40400", null);
        Map<String,Integer> out = ApduRuleStats.bump(m, "00A40400", 10);
        assertEquals(Integer.valueOf(1), out.get("00A40400"));

        Map<String,Integer> m2 = map("00A40400", null, "00CA9F7F", "3");
        Map<String,Integer> out2 = ApduRuleStats.bump(m2, "00B00000", 2);
        assertEquals(2, out2.size());
        assertNull(out2.get("00A40400"));
        assertEquals(Integer.valueOf(3), out2.get("00CA9F7F"));
        assertEquals(Integer.valueOf(1), out2.get("00B00000"));
    }

    // ── encode / decode ──────────────────────────────

    @Test
    public void encodeSortsByCountDescThenPrefixAsc() {
        Map<String,Integer> m = map("00B0", "2", "00A4", "2", "00CA", "5", "00D0", "1");
        assertEquals("00CA=5\n00A4=2\n00B0=2\n00D0=1", ApduRuleStats.encode(m));
    }

    @Test
    public void encodeSkipsInvalidEntriesAndHandlesEmpty() {
        assertEquals("", ApduRuleStats.encode(null));
        assertEquals("", ApduRuleStats.encode(map()));
        Map<String,Integer> m = new LinkedHashMap<>();
        m.put(null, 5);
        m.put("", 4);
        m.put("00A4", null);
        m.put("00B0", 0);
        m.put("00C0", -2);
        m.put("00D0", 1);
        assertEquals("00D0=1", ApduRuleStats.encode(m));
        assertEquals("", ApduRuleStats.encode(map("", "3")));
    }

    @Test
    public void encodeDecodeRoundTrip() {
        Map<String,Integer> m = map("00CA9F7F", "1", "00A40400", "3", "00B00000", "2");
        String enc = ApduRuleStats.encode(m);
        assertEquals("00A40400=3\n00B00000=2\n00CA9F7F=1", enc);
        Map<String,Integer> dec = ApduRuleStats.decode(enc);
        assertEquals(m, dec);
        assertEquals(Integer.valueOf(3), dec.get("00A40400"));
        assertEquals(Integer.valueOf(2), dec.get("00B00000"));
        assertEquals(Integer.valueOf(1), dec.get("00CA9F7F"));
    }

    @Test
    public void decodeNormalizesPrefixAndSumsDuplicates() {
        String text = "00a40400=2\n 00 a4:04 00 =3\r\n00CA=1\n00CA=2";
        Map<String,Integer> dec = ApduRuleStats.decode(text);
        assertEquals(2, dec.size());
        assertEquals(Integer.valueOf(5), dec.get("00A40400"));
        assertEquals(Integer.valueOf(3), dec.get("00CA"));
    }

    @Test
    public void decodeSkipsInvalidLines() {
        String text = "garbage\n\n=1\n00A4=\n00A4=0\n00A4=-1\n00A4=abc\n00A4=1.5\n"
                + "00A4=1=2\nZZ=3\n00G1=2\n=0\n00A4=2147483648\n00B0= 4 ";
        Map<String,Integer> dec = ApduRuleStats.decode(text);
        assertEquals(1, dec.size());
        assertEquals(Integer.valueOf(4), dec.get("00B0"));
        assertFalse(dec.containsKey("00A4"));
    }

    @Test
    public void decodeNullOrEmptyReturnsEmptyMap() {
        assertTrue(ApduRuleStats.decode(null).isEmpty());
        assertTrue(ApduRuleStats.decode("").isEmpty());
        assertTrue(ApduRuleStats.decode("\n\r\n  ").isEmpty());
        assertTrue(ApduRuleStats.decode("bad").isEmpty());
    }

    // ── formatTop ────────────────────────────────────

    @Test
    public void formatTopEmptyReturnsNoStats() {
        assertEquals("尚無規則命中統計", ApduRuleStats.formatTop(null, 5));
        assertEquals("尚無規則命中統計", ApduRuleStats.formatTop(map(), 5));
        Map<String,Integer> invalid = new LinkedHashMap<>();
        invalid.put("00A4", 0);
        invalid.put("00B0", null);
        invalid.put("", 3);
        assertEquals("尚無規則命中統計", ApduRuleStats.formatTop(invalid, 5));
    }

    @Test
    public void formatTopFormatsRanksWithCountDescThenPrefixAsc() {
        Map<String,Integer> m = map("00B0", "2", "00A4", "2", "00CA", "5", "00D0", "1");
        assertEquals("1. 00CA · 5 次\n2. 00A4 · 2 次\n3. 00B0 · 2 次\n4. 00D0 · 1 次",
                ApduRuleStats.formatTop(m, 0));
    }

    @Test
    public void formatTopRespectsMax() {
        Map<String,Integer> m = map("00B0", "2", "00A4", "2", "00CA", "5", "00D0", "1");
        assertEquals("1. 00CA · 5 次\n2. 00A4 · 2 次", ApduRuleStats.formatTop(m, 2));
        String all = "1. 00CA · 5 次\n2. 00A4 · 2 次\n3. 00B0 · 2 次\n4. 00D0 · 1 次";
        assertEquals(all, ApduRuleStats.formatTop(m, 10));
        assertEquals(all, ApduRuleStats.formatTop(m, -1));
    }

    // ── totalHits ────────────────────────────────────

    @Test
    public void totalHitsSumsValues() {
        assertEquals(5, ApduRuleStats.totalHits(map("00A4", "2", "00CA", "3")));
        assertEquals(0, ApduRuleStats.totalHits(null));
        assertEquals(0, ApduRuleStats.totalHits(map()));
    }

    @Test
    public void totalHitsSkipsNullAndNegativeValues() {
        Map<String,Integer> m = map("00A4", null, "00B0", "-4", "00C0", "0", "00D0", "7");
        assertEquals(7, ApduRuleStats.totalHits(m));
        assertEquals(0, ApduRuleStats.totalHits(map("00A4", null, "00B0", "-1")));
    }
}
