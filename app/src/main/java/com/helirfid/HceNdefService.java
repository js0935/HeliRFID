package com.helirfid;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * 模組 3：HCE NDEF Type 4 Tag 模擬（AID D2760000850101）
 * - 多筆 NDEF 記錄（存 SharedPreferences：sim_items，格式見 NdefCodec.itemsToPref）
 * - 支援外部讀卡機寫入（0xD6 UPDATE BINARY）→ 解析回記錄清單並存回 sim_items（sim_written_at 記時間）
 */
public class HceNdefService extends HostApduService {

    public static final String PREF = "hce_v5";
    public static final String KEY_TYPE = "ndef_type";       // 舊版單筆相容
    public static final String KEY_DATA = "ndef_data";
    public static final String KEY_CACHE = "ndef_cache";
    public static final String KEY_ITEMS = "sim_items";      // 多筆記錄（NdefCodec.itemsToPref）
    public static final String KEY_WRITTEN_AT = "sim_written_at";
    public static final String KEY_AID = "sim_aid";
    public static final String KEY_APDU_SCRIPT = "sim_apdu_script";

    public static final int TYPE_NONE = 0;
    public static final int TYPE_TEXT = 1;
    public static final int TYPE_URL = 2;
    public static final int TYPE_PHONE = 3;
    public static final int TYPE_SMS = 4;

    private static final byte[] NDEF_AID = NfcUid.fromHex("D2760000850101");
    private static final byte[] SELECT_AID_00 = {0x00, (byte) 0xA4, 0x04, 0x00};
    private static final byte[] SELECT_AID_0C = {0x00, (byte) 0xA4, 0x04, 0x0C};
    private static final byte[] SELECT_FILE = {0x00, (byte) 0xA4, 0x00, 0x0C, 0x02};
    private static final short FILE_CC = (short) 0xE103;
    private static final short FILE_NDEF = (short) 0xE104;

    private static final int SW_OK = 0x9000;
    private static final int SW_NOT_FOUND = 0x6A82;
    private static final int SW_WRONG_LE = 0x6C00;
    private static final int SW_UNSUPPORTED = 0x6A81;

    private short selectedFile = -1;
    private byte[] ndefMessage;

    @Override
    public void onCreate() {
        super.onCreate();
        reloadFromPrefs();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        reloadFromPrefs();
        return START_STICKY;
    }

    private void reloadFromPrefs() {
        SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
        String items = sp.getString(KEY_ITEMS, "");
        if (items != null && !items.isEmpty()) {
            List<NdefItem> list = NdefCodec.prefToItems(items);
            ndefMessage = list.isEmpty() ? null : NdefCodec.encodeMessage(list);
        } else {
            // 舊版單筆相容
            String cached = sp.getString(KEY_CACHE, "");
            ndefMessage = cached.isEmpty() ? null : NfcUid.fromHex(cached);
        }
    }

    @Override
    public byte[] processCommandApdu(byte[] cmd, Bundle extras) {
        if (cmd == null || cmd.length < 4) return sw(SW_UNSUPPORTED);
        if (match(cmd, SELECT_AID_00) || match(cmd, SELECT_AID_0C)) return handleSelect(cmd);
        if (match(cmd, SELECT_FILE)) return handleSelectFile(cmd);
        if (cmd[0] == 0x00 && cmd[1] == (byte) 0xB0) return handleReadBinary(cmd);
        if (cmd[0] == 0x00 && cmd[1] == (byte) 0xD6) return handleUpdateBinary(cmd);
        return sw(SW_UNSUPPORTED);
    }

    @Override
    public void onDeactivated(int reason) {
        selectedFile = -1;
    }

    private byte[] handleSelect(byte[] cmd) {
        if (cmd.length < 7) return sw(SW_NOT_FOUND);
        int aidLen = cmd[4] & 0xFF;
        if (cmd.length < 5 + aidLen) return sw(SW_NOT_FOUND);
        if (Arrays.equals(Arrays.copyOfRange(cmd, 5, 5 + aidLen), NDEF_AID)) {
            selectedFile = -1;
            return (cmd[3] & 0x0C) != 0 ? buildFci() : sw(SW_OK);
        }
        return sw(SW_NOT_FOUND);
    }

    private byte[] buildFci() {
        byte[] fci = new byte[6 + NDEF_AID.length + 8];
        int o = 0;
        fci[o++] = 0x6F;
        fci[o++] = (byte) (4 + NDEF_AID.length + 8);
        fci[o++] = (byte) 0x84;
        fci[o++] = (byte) NDEF_AID.length;
        System.arraycopy(NDEF_AID, 0, fci, o, NDEF_AID.length);
        o += NDEF_AID.length;
        fci[o++] = (byte) 0xA5;
        fci[o++] = 0x08;
        fci[o++] = 0x06;
        fci[o++] = 0x02;
        fci[o++] = 0x20;
        fci[o++] = (byte) 0xFF;
        fci[o++] = 0x5F;
        fci[o++] = 0x55;
        fci[o++] = 0x01;
        fci[o++] = (byte) 0xFE;
        byte[] resp = Arrays.copyOf(fci, o + 2);
        resp[o] = (byte) (SW_OK >> 8);
        resp[o + 1] = (byte) SW_OK;
        return resp;
    }

    private byte[] handleSelectFile(byte[] cmd) {
        if (cmd.length < 7) return sw(SW_NOT_FOUND);
        short id = (short) ((cmd[5] & 0xFF) << 8 | (cmd[6] & 0xFF));
        if (id == FILE_CC || id == FILE_NDEF) {
            selectedFile = id;
            return sw(SW_OK);
        }
        return sw(SW_NOT_FOUND);
    }

    private byte[] buildCC() {
        byte[] cc = new byte[14];
        cc[0] = 0x00; cc[1] = 0x0E;
        cc[2] = 0x20;
        cc[3] = (byte) 0xFF;
        cc[4] = (byte) 0xFE;
        cc[5] = 0x04; cc[6] = 0x06;
        cc[7] = (byte) 0xE1; cc[8] = 0x04;
        int len = ndefMessage != null ? ndefMessage.length : 0;
        cc[9] = (byte) ((len + 10) >> 8);
        cc[10] = (byte) ((len + 10) & 0xFF);
        cc[11] = 0x00;
        cc[12] = (byte) 0xFF;
        cc[13] = 0x00;
        return cc;
    }

    private byte[] buildNdefFile() {
        if (ndefMessage == null) return new byte[]{0x00, 0x00};
        byte[] out = new byte[2 + ndefMessage.length];
        out[0] = (byte) (ndefMessage.length >> 8);
        out[1] = (byte) (ndefMessage.length & 0xFF);
        System.arraycopy(ndefMessage, 0, out, 2, ndefMessage.length);
        return out;
    }

    private byte[] handleReadBinary(byte[] cmd) {
        if (selectedFile == -1) return sw(SW_NOT_FOUND);
        int offset = ((cmd[2] & 0xFF) << 8) | (cmd[3] & 0xFF);
        int le = (cmd.length >= 5) ? (cmd[4] & 0xFF) : 256;
        if (le == 0) le = 256;
        byte[] data = (selectedFile == FILE_CC) ? buildCC() : buildNdefFile();
        if (offset >= data.length) return sw(offset > data.length ? 0x6B00 : 0x6282);
        int len = Math.min(le, data.length - offset);
        byte[] res = Arrays.copyOfRange(data, offset, offset + len);
        int status = (len < le) ? 0x6282 : SW_OK;
        byte[] resp = new byte[res.length + 2];
        System.arraycopy(res, 0, resp, 0, res.length);
        resp[resp.length - 2] = (byte) (status >> 8);
        resp[resp.length - 1] = (byte) status;
        return resp;
    }

    /** 外部寫入 NDEF（0xD6 UPDATE BINARY）：解析回記錄清單存進 SharedPreferences */
    private byte[] handleUpdateBinary(byte[] cmd) {
        if (selectedFile != FILE_NDEF) return sw(SW_UNSUPPORTED);
        if (cmd.length < 5) return sw(SW_WRONG_LE);
        int dataLen = cmd[4] & 0xFF;
        if (cmd.length < 5 + dataLen) return sw(SW_WRONG_LE);
        int offset = ((cmd[2] & 0xFF) << 8) | (cmd[3] & 0xFF);
        if (offset == 0 && dataLen >= 2) {
            int msgLen = ((cmd[5] & 0xFF) << 8) | (cmd[6] & 0xFF);
            if (dataLen >= 2 + msgLen && msgLen > 0) {
                byte[] raw = Arrays.copyOfRange(cmd, 7, 7 + msgLen);
                ndefMessage = raw;
                List<NdefItem> items = NdefCodec.decodeMessage(raw);
                SharedPreferences.Editor e = getSharedPreferences(PREF, MODE_PRIVATE).edit();
                e.putString(KEY_CACHE, NfcUid.hex(raw));
                if (!items.isEmpty()) {
                    e.putString(KEY_ITEMS, NdefCodec.itemsToPref(items));
                    e.putLong(KEY_WRITTEN_AT, System.currentTimeMillis());
                }
                e.apply();
            }
        }
        return sw(SW_OK);
    }

    private static boolean match(byte[] cmd, byte[] head) {
        if (cmd.length < head.length) return false;
        for (int i = 0; i < head.length; i++) if (cmd[i] != head[i]) return false;
        return true;
    }

    private static byte[] sw(int v) {
        return new byte[]{(byte) (v >> 8), (byte) v};
    }

    // ── 靜態設定 API ──────────────────────────────────────

    /** 套用多筆 NDEF 記錄 */
    public static void applyItems(Context ctx, List<NdefItem> items) {
        String pref = NdefCodec.itemsToPref(items);
        byte[] msg = items == null || items.isEmpty() ? null : NdefCodec.encodeMessage(items);
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_ITEMS, pref)
                .putString(KEY_CACHE, msg == null ? "" : NfcUid.hex(msg))
                .apply();
        ctx.startService(new Intent(ctx, HceNdefService.class));
    }

    /** 舊版單筆 API（保留相容） */
    public static void apply(Context ctx, int type, String data) {
        List<NdefItem> items = new java.util.ArrayList<>();
        if (type != TYPE_NONE && data != null && !data.isEmpty()) items.add(new NdefItem(type, data));
        applyItems(ctx, items);
    }

    public static void clear(Context ctx) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY_ITEMS, "").putString(KEY_CACHE, "")
                .putInt(KEY_TYPE, TYPE_NONE).putString(KEY_DATA, "").apply();
        ctx.startService(new Intent(ctx, HceNdefService.class));
    }

    public static List<NdefItem> getItems(Context ctx) {
        return NdefCodec.prefToItems(ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_ITEMS, ""));
    }

    public static long getWrittenAt(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_WRITTEN_AT, 0);
    }

    public static int getType(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_TYPE, TYPE_NONE);
    }

    public static String getData(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_DATA, "");
    }

    public static String getApduScript(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_APDU_SCRIPT, "");
    }

    public static void setApduScript(Context ctx, String script) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_APDU_SCRIPT, script == null ? "" : script).apply();
    }

    public static String getCustomAid(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_AID, "");
    }

    public static void setCustomAid(Context ctx, String aidHex) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_AID, aidHex == null ? "" : aidHex).apply();
    }

    /** 取得要給 HCE 用的 NDEF 位元組（測試／除錯用） */
    public static byte[] buildNdefBytes(List<NdefItem> items) {
        return items == null || items.isEmpty() ? new byte[0] : NdefCodec.encodeMessage(items);
    }

    static String utf8(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }
}
