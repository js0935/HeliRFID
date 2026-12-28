package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

/** 方向 AC：HCE 實機 APDU 命中紀錄（ApduHitLog）單元測試 */
public class ApduHitLogTest {

    private static final TimeZone GMT8 = TimeZone.getTimeZone("GMT+8");

    @Test
    public void matchedRoundTripAndHexNormalization() {
        ApduHitLog.Entry e = ApduHitLog.matched(1700000000123L, "00 a4:04 00", 3, "00:a4", "90 00");
        assertTrue(e.matched);
        assertEquals(1700000000123L, e.timeMillis);
        assertEquals(3, e.ruleLine);
        assertEquals("00A4", e.prefixHex);
        assertEquals("9000", e.responseHex);
        assertEquals("00A40400", e.apduHex);
        String stored = ApduHitLog.toStorage(e);
        assertEquals("1700000000123|1|3|00A4|9000|00A40400", stored);
        ApduHitLog.Entry back = ApduHitLog.fromStorage(stored);
        assertNotNull(back);
        assertTrue(back.matched);
        assertEquals(e.timeMillis, back.timeMillis);
        assertEquals(e.ruleLine, back.ruleLine);
        assertEquals("00A4", back.prefixHex);
        assertEquals("9000", back.responseHex);
        assertEquals("00A40400", back.apduHex);
    }

    @Test
    public void missedRoundTrip() {
        ApduHitLog.Entry e = ApduHitLog.missed(42L, "00 b0:00 00");
        assertFalse(e.matched);
        assertEquals(0, e.ruleLine);
        assertEquals("", e.prefixHex);
        assertEquals("", e.responseHex);
        assertEquals("00B00000", e.apduHex);
        String stored = ApduHitLog.toStorage(e);
        assertEquals("42|0|0|||00B00000", stored);
        ApduHitLog.Entry back = ApduHitLog.fromStorage(stored);
        assertNotNull(back);
        assertFalse(back.matched);
        assertEquals(42L, back.timeMillis);
        assertEquals(0, back.ruleLine);
        assertEquals("", back.prefixHex);
        assertEquals("", back.responseHex);
        assertEquals("00B00000", back.apduHex);
    }

    @Test
    public void fromStorageRejectsInvalidInput() {
        assertNull(ApduHitLog.fromStorage(null));
        assertNull(ApduHitLog.fromStorage(""));
        assertNull(ApduHitLog.fromStorage("   "));
        assertNull(ApduHitLog.fromStorage("1|1|2|00A4|9000"));            // 欄位不足
        assertNull(ApduHitLog.fromStorage("1|1|2|00A4|9000|00A4|extra")); // 欄位過多
        assertNull(ApduHitLog.fromStorage("x|1|2|00A4|9000|00A4"));       // 時間非數字
        assertNull(ApduHitLog.fromStorage("1|1|x|00A4|9000|00A4"));       // 行號非數字
        assertNull(ApduHitLog.fromStorage("1|2|2|00A4|9000|00A4"));       // matched 非 0/1
        assertNull(ApduHitLog.fromStorage("1|1|2|GG|9000|00A4"));         // 前綴非 hex
        assertNull(ApduHitLog.fromStorage("1|1|2|00A4|90ZZ|00A4"));       // 回應非 hex
        assertNull(ApduHitLog.fromStorage("1|1|2|00A4|9000|00-A4"));      // APDU 非法字元
        assertNull(ApduHitLog.fromStorage("1|1|2|00A4|90:00|00A4"));      // 儲存格式不含冒號
    }

    @Test
    public void fromStorageNormalizesLowercaseHex() {
        ApduHitLog.Entry e = ApduHitLog.fromStorage("7|1|1|00a4|9f7f|00a40400");
        assertNotNull(e);
        assertTrue(e.matched);
        assertEquals(7L, e.timeMillis);
        assertEquals(1, e.ruleLine);
        assertEquals("00A4", e.prefixHex);
        assertEquals("9F7F", e.responseHex);
        assertEquals("00A40400", e.apduHex);
    }

    @Test
    public void toStorageNullReturnsEmpty() {
        assertEquals("", ApduHitLog.toStorage(null));
    }

    @Test
    public void toDisplayMatchedWithLine() {
        ApduHitLog.Entry e = ApduHitLog.matched(0L, "00A40400", 3, "00A4", "9000");
        assertEquals("08:00:00 命中第 3 行（前綴 00A4）→ 回應 9000\nAPDU 00A40400",
                ApduHitLog.toDisplay(e, GMT8));
    }

    @Test
    public void toDisplayMatchedEmptyResponse() {
        ApduHitLog.Entry e = ApduHitLog.matched(0L, "00A4", 1, "00A4", "");
        assertEquals("08:00:00 命中第 1 行（前綴 00A4）→ 回應 （空，僅回狀態字）\nAPDU 00A4",
                ApduHitLog.toDisplay(e, GMT8));
    }

    @Test
    public void toDisplayMatchedLineNonPositiveOmitsLineNumber() {
        ApduHitLog.Entry zero = ApduHitLog.matched(0L, "00A40400", 0, "00A4", "9000");
        assertEquals("08:00:00 命中（前綴 00A4）→ 回應 9000\nAPDU 00A40400",
                ApduHitLog.toDisplay(zero, GMT8));
        ApduHitLog.Entry negative = ApduHitLog.matched(0L, "00A40400", -5, "00A4", "9000");
        assertEquals("08:00:00 命中（前綴 00A4）→ 回應 9000\nAPDU 00A40400",
                ApduHitLog.toDisplay(negative, GMT8));
    }

    @Test
    public void toDisplayMissed() {
        ApduHitLog.Entry e = ApduHitLog.missed(0L, "00B00000");
        assertEquals("08:00:00 未命中（回 6D00）\nAPDU 00B00000", ApduHitLog.toDisplay(e, GMT8));
    }

    @Test
    public void toDisplayNullEntry() {
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.toDisplay(null, GMT8));
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.toDisplay(null, null));
    }

    @Test
    public void formatSummaryWithoutRecord() {
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.formatSummary(0, 0, (ApduHitLog.Entry) null, GMT8));
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.formatSummary(5, 2, (ApduHitLog.Entry) null, null));
    }

    @Test
    public void formatSummaryWithCountsAndLast() {
        ApduHitLog.Entry last = ApduHitLog.matched(0L, "00A40400", 2, "00A4", "9000");
        assertEquals("實機 APDU 紀錄：命中 2 · 未命中 1\n最近：08:00:00 命中第 2 行（前綴 00A4）→ 回應 9000\nAPDU 00A40400",
                ApduHitLog.formatSummary(2, 1, last, GMT8));
        ApduHitLog.Entry missed = ApduHitLog.missed(0L, "00B00000");
        assertEquals("實機 APDU 紀錄：命中 0 · 未命中 1\n最近：08:00:00 未命中（回 6D00）\nAPDU 00B00000",
                ApduHitLog.formatSummary(0, 1, missed, GMT8));
    }

    @Test
    public void formatTimeUsesGivenZoneAndDefault() {
        assertEquals("08:00:00", ApduHitLog.formatTime(0L, GMT8));
        assertEquals("00:00:00", ApduHitLog.formatTime(0L, TimeZone.getTimeZone("GMT")));
        String def = ApduHitLog.formatTime(0L);
        assertTrue(def.matches("\\d{2}:\\d{2}:\\d{2}"));
        assertEquals(ApduHitLog.formatTime(0L, TimeZone.getDefault()), def);
    }

    // ── 方向 AE：最近 N 筆歷史（環狀佇列） ──────────────

    @Test
    public void pushEntryAddsNewestAtFrontAndDoesNotMutateInput() {
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "00B00000");
        ApduHitLog.Entry e2 = ApduHitLog.matched(2L, "00A40400", 1, "00A4", "9000");
        ApduHitLog.Entry e0 = ApduHitLog.matched(3L, "00CA9F7F00", 2, "00CA9F7F", "9F7F029000");
        List<ApduHitLog.Entry> history = new ArrayList<>(Arrays.asList(e1, e2));
        List<ApduHitLog.Entry> pushed = ApduHitLog.pushEntry(history, e0, 10);
        assertEquals(3, pushed.size());
        assertSame(e0, pushed.get(0));
        assertSame(e1, pushed.get(1));
        assertSame(e2, pushed.get(2));
        // 不改動傳入清單
        assertEquals(2, history.size());
        assertSame(e1, history.get(0));
        assertSame(e2, history.get(1));
    }

    @Test
    public void pushEntryTruncatesOldestBeyondLimit() {
        ApduHitLog.Entry e0 = ApduHitLog.missed(0L, "00");
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "01");
        ApduHitLog.Entry e2 = ApduHitLog.missed(2L, "02");
        ApduHitLog.Entry e3 = ApduHitLog.missed(3L, "03");
        List<ApduHitLog.Entry> history = new ArrayList<>(Arrays.asList(e1, e2, e3));
        List<ApduHitLog.Entry> pushed = ApduHitLog.pushEntry(history, e0, 2);
        assertEquals(2, pushed.size());
        assertSame(e0, pushed.get(0));
        assertSame(e1, pushed.get(1));
        // null history 視為空
        List<ApduHitLog.Entry> fromNull = ApduHitLog.pushEntry(null, e0, 1);
        assertEquals(1, fromNull.size());
        assertSame(e0, fromNull.get(0));
    }

    @Test
    public void pushEntryHandlesNullEntryAndNullHistory() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 1, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "00B00000");
        ApduHitLog.Entry e2 = ApduHitLog.missed(2L, "00C00000");
        List<ApduHitLog.Entry> history = new ArrayList<>(Arrays.asList(e1, e2));
        // e 為 null：原樣回新清單（仍是新物件、不改動傳入清單、套用 limit）
        List<ApduHitLog.Entry> same = ApduHitLog.pushEntry(history, null, 10);
        assertEquals(2, same.size());
        assertSame(e1, same.get(0));
        assertSame(e2, same.get(1));
        List<ApduHitLog.Entry> limited = ApduHitLog.pushEntry(history, null, 1);
        assertEquals(1, limited.size());
        assertSame(e1, limited.get(0));
        // null history + null entry
        assertTrue(ApduHitLog.pushEntry(null, null, 10).isEmpty());
        // 清單中的 null entry 會略過，保持順序
        List<ApduHitLog.Entry> withNull = new ArrayList<>(Arrays.asList(e1, null, e2));
        List<ApduHitLog.Entry> cleaned = ApduHitLog.pushEntry(withNull, e0, 10);
        assertEquals(3, cleaned.size());
        assertSame(e0, cleaned.get(0));
        assertSame(e1, cleaned.get(1));
        assertSame(e2, cleaned.get(2));
    }

    @Test
    public void pushEntryNonPositiveLimitReturnsEmpty() {
        ApduHitLog.Entry e0 = ApduHitLog.missed(0L, "00");
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "01");
        List<ApduHitLog.Entry> history = new ArrayList<>(Arrays.asList(e1));
        assertTrue(ApduHitLog.pushEntry(history, e0, 0).isEmpty());
        assertTrue(ApduHitLog.pushEntry(history, e0, -5).isEmpty());
        assertTrue(ApduHitLog.pushEntry(null, e0, 0).isEmpty());
        // 原清單不變
        assertEquals(1, history.size());
        assertSame(e1, history.get(0));
    }

    @Test
    public void encodeDecodeHistoryRoundTripPreservesOrder() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(3L, "00A40400", 2, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(2L, "00B00000");
        ApduHitLog.Entry e2 = ApduHitLog.matched(1L, "00CA9F7F00", 5, "00CA9F7F", "");
        List<ApduHitLog.Entry> list = Arrays.asList(e0, e1, e2);
        String encoded = ApduHitLog.encodeHistory(list);
        assertEquals(ApduHitLog.toStorage(e0) + "\n" + ApduHitLog.toStorage(e1) + "\n"
                + ApduHitLog.toStorage(e2), encoded);

        List<ApduHitLog.Entry> decoded = ApduHitLog.decodeHistory(encoded, 0);
        assertEquals(3, decoded.size());
        assertNotNull(decoded.get(0));
        assertTrue(decoded.get(0).matched);
        assertEquals(3L, decoded.get(0).timeMillis);
        assertEquals(2, decoded.get(0).ruleLine);
        assertEquals("00A4", decoded.get(0).prefixHex);
        assertEquals("9000", decoded.get(0).responseHex);
        assertEquals("00A40400", decoded.get(0).apduHex);
        assertFalse(decoded.get(1).matched);
        assertEquals("00B00000", decoded.get(1).apduHex);
        assertTrue(decoded.get(2).matched);
        assertEquals("", decoded.get(2).responseHex);
        assertEquals("00CA9F7F00", decoded.get(2).apduHex);

        // limit > 0 只取前 limit 筆（最新在前）；limit <= 0 不截
        List<ApduHitLog.Entry> top2 = ApduHitLog.decodeHistory(encoded, 2);
        assertEquals(2, top2.size());
        assertEquals(3L, top2.get(0).timeMillis);
        assertEquals(2L, top2.get(1).timeMillis);
        assertEquals(3, ApduHitLog.decodeHistory(encoded, -1).size());
    }

    @Test
    public void decodeHistorySkipsInvalidAndEmptyLines() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 1, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "00B00000");
        String text = "garbage\n\n" + ApduHitLog.toStorage(e0) + "\r\nbad|line\n"
                + ApduHitLog.toStorage(e1) + "\n";
        List<ApduHitLog.Entry> decoded = ApduHitLog.decodeHistory(text, 10);
        assertEquals(2, decoded.size());
        assertEquals("00A40400", decoded.get(0).apduHex);
        assertEquals("00B00000", decoded.get(1).apduHex);
        // null／空字串 → 空清單
        assertTrue(ApduHitLog.decodeHistory(null, 10).isEmpty());
        assertTrue(ApduHitLog.decodeHistory("", 10).isEmpty());
        assertTrue(ApduHitLog.decodeHistory("garbage\n\n", 10).isEmpty());
    }

    @Test
    public void encodeHistorySkipsNullsAndHandlesEmpty() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 1, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(1L, "00B00000");
        assertEquals("", ApduHitLog.encodeHistory(null));
        assertEquals("", ApduHitLog.encodeHistory(new ArrayList<ApduHitLog.Entry>()));
        assertEquals("", ApduHitLog.encodeHistory(Arrays.asList((ApduHitLog.Entry) null)));
        assertEquals(ApduHitLog.toStorage(e0) + "\n" + ApduHitLog.toStorage(e1),
                ApduHitLog.encodeHistory(Arrays.asList(e0, null, e1)));
    }

    @Test
    public void toDisplayListEmptyOrAllNullReturnsNoRecord() {
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.toDisplayList(null, GMT8, 10));
        assertEquals("尚無實機 APDU 紀錄",
                ApduHitLog.toDisplayList(new ArrayList<ApduHitLog.Entry>(), GMT8, 10));
        assertEquals("尚無實機 APDU 紀錄",
                ApduHitLog.toDisplayList(Arrays.asList(null, null), GMT8, 10));
    }

    @Test
    public void toDisplayListNumbersEntriesAndSkipsNulls() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 3, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(0L, "00B00000");
        String display = ApduHitLog.toDisplayList(Arrays.asList(e0, null, e1), GMT8, 10);
        assertEquals("#1 08:00:00 命中第 3 行（前綴 00A4）→ 回應 9000\n"
                + "APDU 00A40400\n"
                + "#2 08:00:00 未命中（回 6D00）\n"
                + "APDU 00B00000", display);
    }

    @Test
    public void toDisplayListRespectsMax() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 1, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(0L, "00B00000");
        ApduHitLog.Entry e2 = ApduHitLog.matched(0L, "00CA9F7F00", 2, "00CA9F7F", "9F7F029000");
        List<ApduHitLog.Entry> list = Arrays.asList(e0, e1, e2);
        String max1 = ApduHitLog.toDisplayList(list, GMT8, 1);
        assertEquals("#1 08:00:00 命中第 1 行（前綴 00A4）→ 回應 9000\nAPDU 00A40400", max1);
        // max <= 0 不截
        String all = ApduHitLog.toDisplayList(list, GMT8, 0);
        assertTrue(all.startsWith("#1 "));
        assertTrue(all.contains("#2 "));
        assertTrue(all.contains("#3 "));
        assertEquals(all, ApduHitLog.toDisplayList(list, GMT8, -1));
    }

    @Test
    public void formatSummaryListEmptyReturnsNoRecord() {
        assertEquals("尚無實機 APDU 紀錄",
                ApduHitLog.formatSummary(0, 0, (List<ApduHitLog.Entry>) null, GMT8));
        assertEquals("尚無實機 APDU 紀錄",
                ApduHitLog.formatSummary(3, 2, new ArrayList<ApduHitLog.Entry>(), null));
        assertEquals("尚無實機 APDU 紀錄",
                ApduHitLog.formatSummary(1, 1, Arrays.asList((ApduHitLog.Entry) null), GMT8));
    }

    @Test
    public void formatSummaryListWithCountsAndHistoryLimitedToTen() {
        ApduHitLog.Entry e0 = ApduHitLog.matched(0L, "00A40400", 2, "00A4", "9000");
        ApduHitLog.Entry e1 = ApduHitLog.missed(0L, "00B00000");
        String summary = ApduHitLog.formatSummary(1, 1, Arrays.asList(e0, e1), GMT8);
        assertEquals("實機 APDU 紀錄：命中 1 · 未命中 1\n"
                + "#1 08:00:00 命中第 2 行（前綴 00A4）→ 回應 9000\n"
                + "APDU 00A40400\n"
                + "#2 08:00:00 未命中（回 6D00）\n"
                + "APDU 00B00000", summary);

        // 超過 DEFAULT_HISTORY_LIMIT 時只顯示前 10 筆
        List<ApduHitLog.Entry> twelve = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            twelve.add(ApduHitLog.missed(i, String.format("%02X", i)));
        }
        String capped = ApduHitLog.formatSummary(0, 12, twelve, GMT8);
        assertTrue(capped.startsWith("實機 APDU 紀錄：命中 0 · 未命中 12\n#1 "));
        assertTrue(capped.contains("#10 "));
        assertFalse(capped.contains("#11 "));
        assertFalse(capped.contains("#12 "));
    }
}
