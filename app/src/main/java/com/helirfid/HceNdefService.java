package com.helirfid;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;

import java.util.Arrays;

/** 模組 3：HCE NDEF Type 4 Tag 模擬（AID D2760000850101） */
public class HceNdefService extends HostApduService {

    private static final String PREF = "hce_v5";
    private static final String KEY_TYPE = "ndef_type";
    private static final String KEY_DATA = "ndef_data";
    private static final String KEY_CACHE = "ndef_cache";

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
        String cached = getSharedPreferences(PREF, MODE_PRIVATE).getString(KEY_CACHE, "");
        if (!cached.isEmpty()) ndefMessage = NfcUid.fromHex(cached);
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

    private byte[] handleUpdateBinary(byte[] cmd) {
        if (selectedFile != FILE_NDEF) return sw(SW_UNSUPPORTED);
        if (cmd.length < 5) return sw(SW_WRONG_LE);
        int dataLen = cmd[4] & 0xFF;
        if (cmd.length < 5 + dataLen) return sw(SW_WRONG_LE);
        int offset = ((cmd[2] & 0xFF) << 8) | (cmd[3] & 0xFF);
        if (offset == 0 && dataLen >= 2) {
            int msgLen = ((cmd[5] & 0xFF) << 8) | (cmd[6] & 0xFF);
            if (dataLen >= 2 + msgLen) {
                ndefMessage = Arrays.copyOfRange(cmd, 7, 7 + msgLen);
                getSharedPreferences(PREF, MODE_PRIVATE).edit()
                        .putString(KEY_CACHE, NfcUid.hex(ndefMessage)).apply();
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

    public static void apply(Context ctx, int type, String data) {
        SharedPreferences.Editor e = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit();
        e.putInt(KEY_TYPE, type).putString(KEY_DATA, data == null ? "" : data).apply();

        byte[] msg = buildMessage(type, data);
        e.putString(KEY_CACHE, msg == null ? "" : NfcUid.hex(msg)).apply();

        Intent i = new Intent(ctx, HceNdefService.class);
        i.putExtra("reload", true);
        ctx.startService(i);
    }

    public static void clear(Context ctx) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putInt(KEY_TYPE, TYPE_NONE).putString(KEY_DATA, "").putString(KEY_CACHE, "").apply();
        Intent i = new Intent(ctx, HceNdefService.class);
        i.putExtra("reload", true);
        ctx.startService(i);
    }

    public static int getType(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_TYPE, TYPE_NONE);
    }

    public static String getData(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_DATA, "");
    }

    private static byte[] buildMessage(int type, String data) {
        if (data == null || data.isEmpty() || type == TYPE_NONE) return null;
        try {
            NdefRecord rec;
            switch (type) {
                case TYPE_URL:
                    rec = NdefRecord.createUri(data.startsWith("http") ? data : "https://" + data);
                    break;
                case TYPE_PHONE:
                    rec = NdefRecord.createUri("tel:" + data.replaceAll("[^0-9+]", ""));
                    break;
                case TYPE_SMS: {
                    String[] p = data.split("\\|", 2);
                    rec = NdefRecord.createUri("sms:" + p[0] + "?body=" + android.net.Uri.encode(p.length > 1 ? p[1] : ""));
                    break;
                }
                default:
                    rec = NdefRecord.createTextRecord("zh-TW", data);
                    break;
            }
            return new NdefMessage(new NdefRecord[]{rec}).toByteArray();
        } catch (Exception e) {
            return null;
        }
    }
}
