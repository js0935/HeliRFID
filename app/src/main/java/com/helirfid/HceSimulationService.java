package com.helirfid;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class HceSimulationService extends HostApduService {

    private static final String PREF_NAME = "hce_profiles";
    private static final String KEY_ACTIVE = "active_profile";
    private static final String PREF_NDEF = "hce_ndef";
    private static final String KEY_NDEF_TYPE = "ndef_type";
    private static final String KEY_NDEF_DATA = "ndef_data";
    public static final int NDEF_TYPE_NONE = 0;
    public static final int NDEF_TYPE_TEXT = 1;
    public static final int NDEF_TYPE_URL = 2;
    public static final int NDEF_TYPE_PHONE = 3;
    public static final int NDEF_TYPE_SMS = 4;

    // ── 方向 B：多筆 NDEF 記錄 / 外部寫入 / 自訂 APDU 腳本 ──
    /** SharedPreferences 名稱（多筆 NDEF 記錄、外部寫入時間、自訂 AID / APDU 腳本） */
    public static final String PREF = "hce_v5";
    public static final String KEY_ITEMS = "sim_items";
    public static final String KEY_WRITTEN_AT = "sim_written_at";
    public static final String KEY_AID = "sim_aid";
    public static final String KEY_APDU_SCRIPT = "sim_apdu_script";

    // ── 方向 AC：HCE 實機 APDU 命中紀錄 ──
    public static final String KEY_APDU_LAST_HIT = "apdu_last_hit";
    public static final String KEY_APDU_HIT_COUNT = "apdu_hit_count";
    public static final String KEY_APDU_MISS_COUNT = "apdu_miss_count";
    public static final String KEY_APDU_HISTORY = "apdu_history";
    public static final String KEY_APDU_RULE_STATS = "apdu_rule_stats";
    public static final int DEFAULT_RULE_STATS_LIMIT = 20;

    private static final byte[] NDEF_AID = Converter.hexToBytes("D2760000850101");
    private static final byte[] SELECT_AID_HEAD_00 = {0x00, (byte)0xA4, 0x04, 0x00};
    private static final byte[] SELECT_AID_HEAD_0C = {0x00, (byte)0xA4, 0x04, 0x0C};
    private static final byte[] SELECT_FILE_APDU = {0x00, (byte)0xA4, 0x00, 0x0C, 0x02};
    private static final byte[] READ_BINARY = {0x00, (byte)0xB0};
    private static final byte[] UPDATE_BINARY = {0x00, (byte)0xD6};

    private static final int SW_SUCCESS = 0x9000;
    private static final int SW_NOT_FOUND = 0x6A82;
    private static final int SW_WRONG_LE = 0x6C00;
    private static final int SW_UNSUPPORTED = 0x6A81;

    private static final short FILE_ID_CC = (short)0xE103;
    private static final short FILE_ID_NDEF = (short)0xE104;

    private short selectedFile = -1;
    private byte[] ndefMessage;

    private byte[] buildCC() {
        byte[] cc = new byte[14];
        cc[0] = 0x00; cc[1] = 0x0E;
        cc[2] = 0x20;
        cc[3] = (byte)0xFF;
        cc[4] = (byte)0xFE;
        cc[5] = 0x04; cc[6] = 0x06;
        cc[7] = (byte)0xE1; cc[8] = 0x04;
        int ndefLen = (ndefMessage != null) ? ndefMessage.length : 0;
        cc[9] = (byte)((ndefLen + 10) >> 8);
        cc[10] = (byte)((ndefLen + 10) & 0xFF);
        cc[11] = 0x00;
        cc[12] = (byte)0xFF;
        cc[13] = 0x00;
        return cc;
    }

    private byte[] buildNDEF() {
        if (ndefMessage == null) return new byte[]{0x00, 0x00};
        byte[] result = new byte[2 + ndefMessage.length];
        result[0] = (byte)(ndefMessage.length >> 8);
        result[1] = (byte)(ndefMessage.length & 0xFF);
        System.arraycopy(ndefMessage, 0, result, 2, ndefMessage.length);
        return result;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        loadNdefMessage();
        loadActiveProfile();
        reloadItemsFromPrefs();
    }

    @Override
    public int onStartCommand(android.content.Intent intent, int flags, int startId) {
        if (intent == null) return START_STICKY;
        if (intent.hasExtra("reload_items")) {
            reloadItemsFromPrefs();
        }
        if (intent.hasExtra("profile_data")) {
            updateNdefMessage(
                    intent.getStringExtra("profile_uid"),
                    intent.getStringExtra("profile_name"),
                    intent.getStringExtra("profile_atqa"),
                    intent.getStringExtra("profile_sak"),
                    intent.getStringExtra("profile_tech"));
        }
        if (intent.hasExtra("custom_ndef")) {
            int type = intent.getIntExtra("ndef_type", NDEF_TYPE_NONE);
            String data = intent.getStringExtra("ndef_data");
            setCustomNdef(type, data);
            buildCustomNdefMessage(type, data);
        }
        return START_STICKY;
    }

    @Override
    public byte[] processCommandApdu(byte[] commandApdu, Bundle extras) {
        if (commandApdu == null || commandApdu.length < 4)
            return getStatusWord(SW_UNSUPPORTED);

        if (matchApdu(commandApdu, SELECT_AID_HEAD_00) || matchApdu(commandApdu, SELECT_AID_HEAD_0C))
            return handleSelect(commandApdu);
        if (matchApdu(commandApdu, SELECT_FILE_APDU))
            return handleSelectFile(commandApdu);
        if (commandApdu[0] == READ_BINARY[0] && commandApdu[1] == READ_BINARY[1])
            return handleReadBinary(commandApdu);
        if (commandApdu[0] == UPDATE_BINARY[0] && commandApdu[1] == UPDATE_BINARY[1])
            return handleUpdateBinary(commandApdu);

        return getStatusWord(SW_UNSUPPORTED);
    }

    @Override
    public void onDeactivated(int reason) {
        selectedFile = -1;
    }

    private byte[] handleSelect(byte[] cmd) {
        if (cmd.length < 7) return getStatusWord(SW_NOT_FOUND);
        int aidLen = cmd[4] & 0xFF;
        if (cmd.length < 5 + aidLen) return getStatusWord(SW_NOT_FOUND);

        if (Arrays.equals(Arrays.copyOfRange(cmd, 5, 5 + aidLen), NDEF_AID)) {
            selectedFile = -1;
            return (cmd[3] & 0x0C) != 0 ? buildFci() : getStatusWord(SW_SUCCESS);
        }
        return getStatusWord(SW_NOT_FOUND);
    }

    private byte[] buildFci() {
        byte[] aid = NDEF_AID;
        byte[] fci = new byte[6 + aid.length + 8];
        int off = 0;
        fci[off++] = (byte)0x6F;
        fci[off++] = (byte)(4 + aid.length + 8);
        fci[off++] = (byte)0x84;
        fci[off++] = (byte)aid.length;
        System.arraycopy(aid, 0, fci, off, aid.length);
        off += aid.length;
        fci[off++] = (byte)0xA5;
        fci[off++] = 0x08;
        fci[off++] = 0x06;
        fci[off++] = 0x02;
        fci[off++] = 0x20;
        fci[off++] = (byte)0xFF;
        fci[off++] = 0x5F;
        fci[off++] = 0x55;
        fci[off++] = 0x01;
        fci[off++] = (byte)0xFE;
        byte[] resp = Arrays.copyOf(fci, off + 2);
        resp[off] = (byte)(SW_SUCCESS >> 8);
        resp[off + 1] = (byte)(SW_SUCCESS & 0xFF);
        return resp;
    }

    private byte[] handleSelectFile(byte[] cmd) {
        if (cmd.length < 7) return getStatusWord(SW_NOT_FOUND);
        short fileId = (short)((cmd[5] & 0xFF) << 8 | (cmd[6] & 0xFF));
        if (fileId == FILE_ID_CC || fileId == FILE_ID_NDEF) {
            selectedFile = fileId;
            return getStatusWord(SW_SUCCESS);
        }
        return getStatusWord(SW_NOT_FOUND);
    }

    private byte[] handleReadBinary(byte[] cmd) {
        if (selectedFile == -1) return getStatusWord(SW_NOT_FOUND);
        int offset = ((cmd[2] & 0xFF) << 8) | (cmd[3] & 0xFF);
        int le = (cmd.length >= 5) ? (cmd[4] & 0xFF) : 256;
        if (le == 0) le = 256;

        byte[] data = (selectedFile == FILE_ID_CC) ? buildCC() : buildNDEF();

        if (offset >= data.length)
            return getStatusWord(offset > data.length ? 0x6B00 : 0x6282);

        int len = Math.min(le, data.length - offset);
        byte[] result = Arrays.copyOfRange(data, offset, offset + len);
        int sw = (len < le) ? 0x6282 : SW_SUCCESS;
        byte[] response = new byte[result.length + 2];
        System.arraycopy(result, 0, response, 0, result.length);
        response[response.length - 2] = (byte)(sw >> 8);
        response[response.length - 1] = (byte)(sw & 0xFF);
        return response;
    }

    private byte[] handleUpdateBinary(byte[] cmd) {
        if (selectedFile != FILE_ID_NDEF) return getStatusWord(SW_UNSUPPORTED);
        if (cmd.length < 5) return getStatusWord(SW_WRONG_LE);
        int dataLen = cmd[4] & 0xFF;
        if (cmd.length < 5 + dataLen) return getStatusWord(SW_WRONG_LE);

        int offset = ((cmd[2] & 0xFF) << 8) | (cmd[3] & 0xFF);
        if (offset == 0 && dataLen >= 2) {
            int msgLen = ((cmd[5] & 0xFF) << 8) | (cmd[6] & 0xFF);
            if (dataLen >= 2 + msgLen) {
                ndefMessage = Arrays.copyOfRange(cmd, 7, 7 + msgLen);
                saveNdefMessage();
                // 方向 B：外部寫入的 NDEF → 解析回記錄清單，存 sim_items 並記時間
                java.util.List<NdefItem> items = NdefCodec.decodeMessage(ndefMessage);
                if (!items.isEmpty()) {
                    getSharedPreferences(PREF, MODE_PRIVATE).edit()
                            .putString(KEY_ITEMS, NdefCodec.itemsToPref(items))
                            .putLong(KEY_WRITTEN_AT, System.currentTimeMillis())
                            .apply();
                }
            }
        }
        return getStatusWord(SW_SUCCESS);
    }

    private static boolean matchApdu(byte[] cmd, byte[] head) {
        if (cmd.length < head.length) return false;
        for (int i = 0; i < head.length; i++) {
            if (cmd[i] != head[i]) return false;
        }
        return true;
    }

    private static byte[] getStatusWord(int sw) {
        return new byte[]{(byte)(sw >> 8), (byte)(sw & 0xFF)};
    }

    private void updateNdefMessage(String uid, String name, String atqa, String sak, String tech) {
        if (uid == null || uid.isEmpty()) {
            ndefMessage = null;
            return;
        }
        StringBuilder sb = new StringBuilder("HeliRFID Card Info\n");
        if (name != null && !name.isEmpty()) sb.append("名稱: ").append(name).append("\n");
        sb.append("UID: ").append(uid).append("\n");
        if (atqa != null && !atqa.isEmpty() && !atqa.equals("0")) sb.append("ATQA: ").append(atqa).append("\n");
        if (sak != null && !sak.isEmpty() && !sak.equals("0")) sb.append("SAK: ").append(sak).append("\n");
        if (tech != null && !tech.isEmpty()) sb.append("技術: ").append(tech);
        ndefMessage = buildNdefTextRecord(sb.toString().getBytes());
        saveNdefMessage();
    }

    private static byte[] buildNdefTextRecord(byte[] textBytes) {
        int payloadLen = 3 + textBytes.length;
        byte[] record = new byte[4 + payloadLen];
        record[0] = (byte)0xD1;
        record[1] = 0x01;
        record[2] = (byte)payloadLen;
        record[3] = 'T';
        record[4] = 0x02;
        record[5] = 'e'; record[6] = 'n';
        System.arraycopy(textBytes, 0, record, 7, textBytes.length);
        return record;
    }

    private void loadActiveProfile() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String s = prefs.getString(KEY_ACTIVE, "");
        if (s.isEmpty()) return;
        HceCardProfile profile = HceCardProfile.fromStorageString(s);
        if (profile != null) {
            updateNdefMessage(profile.getUid(), profile.getName(),
                    profile.getAtqa(), profile.getSak(), profile.getTechTypes());
        }
    }

    private void buildCustomNdefMessage(int type, String data) {
        if (data == null || data.isEmpty()) {
            ndefMessage = null;
            return;
        }
        try {
            NdefRecord record;
            switch (type) {
                case NDEF_TYPE_URL:
                    record = NdefRecord.createUri(data.startsWith("http") ? data : "https://" + data);
                    break;
                case NDEF_TYPE_PHONE:
                    record = NdefRecord.createUri("tel:" + data.replaceAll("[^0-9+]", ""));
                    break;
                case NDEF_TYPE_SMS: {
                    String[] parts = data.split("\\|", 2);
                    record = NdefRecord.createUri("sms:" + parts[0] + "?body="
                            + android.net.Uri.encode(parts.length > 1 ? parts[1] : ""));
                    break;
                }
                default:
                    record = NdefRecord.createTextRecord("zh-TW", data);
                    break;
            }
            ndefMessage = new NdefMessage(new NdefRecord[]{record}).toByteArray();
        } catch (Exception ignored) {
            ndefMessage = null;
        }
    }

    private void setCustomNdef(int type, String data) {
        getSharedPreferences(PREF_NDEF, MODE_PRIVATE).edit()
                .putInt(KEY_NDEF_TYPE, type)
                .putString(KEY_NDEF_DATA, data != null ? data : "")
                .apply();
    }

    private void saveNdefMessage() {
        getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit()
                .putString("cached_ndef", ndefMessage != null ? Converter.bytesToHex(ndefMessage) : "")
                .apply();
    }

    private void loadNdefMessage() {
        String cached = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getString("cached_ndef", "");
        if (!cached.isEmpty()) {
            ndefMessage = Converter.hexToBytes(cached);
        }
    }

    public static void setCustomNdefData(Context context, int type, String data) {
        context.getSharedPreferences(PREF_NDEF, Context.MODE_PRIVATE).edit()
                .putInt(KEY_NDEF_TYPE, type)
                .putString(KEY_NDEF_DATA, data != null ? data : "")
                .apply();
        Intent intent = new Intent(context, HceSimulationService.class);
        intent.putExtra("custom_ndef", true);
        intent.putExtra("ndef_type", type);
        intent.putExtra("ndef_data", data);
        context.startService(intent);
    }

    public static void clearCustomNdef(Context context) {
        context.getSharedPreferences(PREF_NDEF, Context.MODE_PRIVATE).edit()
                .putInt(KEY_NDEF_TYPE, NDEF_TYPE_NONE)
                .remove(KEY_NDEF_DATA)
                .apply();
        Intent intent = new Intent(context, HceSimulationService.class);
        intent.putExtra("profile_data", true);
        context.startService(intent);
    }

    public static int getNdefType(Context context) {
        return context.getSharedPreferences(PREF_NDEF, Context.MODE_PRIVATE)
                .getInt(KEY_NDEF_TYPE, NDEF_TYPE_NONE);
    }

    public static String getNdefData(Context context) {
        return context.getSharedPreferences(PREF_NDEF, Context.MODE_PRIVATE)
                .getString(KEY_NDEF_DATA, "");
    }

    public static boolean isCustomNdefActive(Context context) {
        return context.getSharedPreferences(PREF_NDEF, Context.MODE_PRIVATE)
                .getInt(KEY_NDEF_TYPE, NDEF_TYPE_NONE) != NDEF_TYPE_NONE;
    }

    public static void setActiveProfile(Context context, HceCardProfile profile) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        if (profile != null) {
            prefs.edit().putString(KEY_ACTIVE, profile.toStorageString()).apply();
        } else {
            prefs.edit().remove(KEY_ACTIVE).apply();
        }
    }

    public static HceCardProfile getActiveProfile(Context context) {
        String s = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE, "");
        return s.isEmpty() ? null : HceCardProfile.fromStorageString(s);
    }

    // ── 方向 B：多筆 NDEF 記錄 / 外部寫入 / 自訂 AID・APDU 腳本 ──────────

    /** 套用多筆 NDEF 記錄（存 sim_items + cached_ndef，並通知 service reload） */
    public static void applyItems(Context context, List<NdefItem> items) {
        String pref = NdefCodec.itemsToPref(items);
        byte[] msg = (items == null || items.isEmpty()) ? null : NdefCodec.encodeMessage(items);
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_ITEMS, pref)
                .apply();
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("cached_ndef", msg == null ? "" : Converter.bytesToHex(msg))
                .apply();
        Intent intent = new Intent(context, HceSimulationService.class);
        intent.putExtra("reload_items", true);
        context.startService(intent);
    }

    public static void clearItems(Context context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_ITEMS, "")
                .remove(KEY_WRITTEN_AT)
                .apply();
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("cached_ndef", "")
                .apply();
        Intent intent = new Intent(context, HceSimulationService.class);
        intent.putExtra("reload_items", true);
        context.startService(intent);
    }

    public static List<NdefItem> getItems(Context context) {
        return NdefCodec.prefToItems(
                context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_ITEMS, ""));
    }

    public static long getWrittenAt(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_WRITTEN_AT, 0);
    }

    public static byte[] buildNdefBytes(List<NdefItem> items) {
        return (items == null || items.isEmpty()) ? new byte[0] : NdefCodec.encodeMessage(items);
    }

    public static String getApduScript(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_APDU_SCRIPT, "");
    }

    public static void setApduScript(Context context, String script) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_APDU_SCRIPT, script == null ? "" : script)
                .apply();
        Intent intent = new Intent(context, HceApduService.class);
        context.startService(intent);
    }

    public static String getCustomAid(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_AID, "");
    }

    public static void setCustomAid(Context context, String aidHex) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_AID, aidHex == null ? "" : aidHex)
                .apply();
    }

    // ── 方向 AC：實機 APDU 命中紀錄存取 ──

    /** 記錄一次實機 APDU（最近一次＋命中／未命中計數＋最近 10 筆歷史＋規則命中統計），存於 PREF "hce_v5" */
    public static synchronized void recordApduHit(Context context, ApduHitLog.Entry e) {
        if (context == null || e == null) return;
        SharedPreferences sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String key = e.matched ? KEY_APDU_HIT_COUNT : KEY_APDU_MISS_COUNT;
        int count = sp.getInt(key, 0);
        String existing = sp.getString(KEY_APDU_HISTORY, "");
        String history = ApduHitLog.encodeHistory(
                ApduHitLog.pushEntry(ApduHitLog.decodeHistory(existing, 0), e,
                        ApduHitLog.DEFAULT_HISTORY_LIMIT));
        SharedPreferences.Editor editor = sp.edit()
                .putString(KEY_APDU_LAST_HIT, ApduHitLog.toStorage(e))
                .putString(KEY_APDU_HISTORY, history)
                .putInt(key, count + 1);
        if (e.matched) {
            String rawStats = sp.getString(KEY_APDU_RULE_STATS, "");
            String stats = ApduRuleStats.encode(ApduRuleStats.bump(
                    ApduRuleStats.decode(rawStats), e.prefixHex, DEFAULT_RULE_STATS_LIMIT));
            editor.putString(KEY_APDU_RULE_STATS, stats);
        }
        editor.apply();
    }

    public static ApduHitLog.Entry getLastApduHit(Context context) {
        return ApduHitLog.fromStorage(
                context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_APDU_LAST_HIT, null));
    }

    /** 方向 AE：最近 10 筆實機 APDU 歷史（最新在前）；沒有紀錄回空清單 */
    public static List<ApduHitLog.Entry> getApduHistory(Context context) {
        String raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY_APDU_HISTORY, "");
        return ApduHitLog.decodeHistory(raw, ApduHitLog.DEFAULT_HISTORY_LIMIT);
    }

    /** 方向 AG：規則命中統計（前綴 hex → 命中次數）；沒有紀錄回空 map */
    public static Map<String,Integer> getApduRuleStats(Context context) {
        String raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY_APDU_RULE_STATS, "");
        return ApduRuleStats.decode(raw);
    }

    public static int getApduHitCount(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_APDU_HIT_COUNT, 0);
    }

    public static int getApduMissCount(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_APDU_MISS_COUNT, 0);
    }

    public static void clearApduHitStats(Context context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .remove(KEY_APDU_LAST_HIT)
                .remove(KEY_APDU_HIT_COUNT)
                .remove(KEY_APDU_MISS_COUNT)
                .remove(KEY_APDU_HISTORY)
                .remove(KEY_APDU_RULE_STATS)
                .apply();
    }

    /** 把 sim_items 的記錄組成 NDEF 檔（沒有的話保留原本 cached/profile 的內容） */
    private void reloadItemsFromPrefs() {
        String items = getSharedPreferences(PREF, MODE_PRIVATE).getString(KEY_ITEMS, "");
        if (items != null && !items.isEmpty()) {
            List<NdefItem> list = NdefCodec.prefToItems(items);
            if (!list.isEmpty()) {
                ndefMessage = NdefCodec.encodeMessage(list);
                return;
            }
        }
        loadNdefMessage();
        loadActiveProfile();
    }
}
