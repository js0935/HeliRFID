package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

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
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.formatSummary(0, 0, null, GMT8));
        assertEquals("尚無實機 APDU 紀錄", ApduHitLog.formatSummary(5, 2, null, null));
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
}
