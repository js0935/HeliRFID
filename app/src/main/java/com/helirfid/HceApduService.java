package com.helirfid;

import android.content.SharedPreferences;
import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;

/**
 * 自訂 AID / APDU 腳本模擬：
 * 讀 SharedPreferences 的 sim_apdu_script（每行 指令前綴hex=回應hex），
 * 最長前綴命中就回對應 bytes，未命中回 6D00。
 */
public class HceApduService extends HostApduService {

    public static final String DEFAULT_AID = "A0000002471001";
    private static final byte[] SW_6D00 = {0x6D, 0x00};

    private ApduScript script;

    @Override
    public void onCreate() {
        super.onCreate();
        reload();
    }

    @Override
    public int onStartCommand(android.content.Intent intent, int flags, int startId) {
        reload();
        return START_STICKY;
    }

    private void reload() {
        SharedPreferences sp = getSharedPreferences(HceSimulationService.PREF, MODE_PRIVATE);
        script = ApduScript.parse(sp.getString(HceSimulationService.KEY_APDU_SCRIPT, ""));
    }

    @Override
    public byte[] processCommandApdu(byte[] apdu, Bundle extras) {
        if (script == null) reload();
        String apduHex = ApduScript.bytesToHex(apdu);
        ApduScript.Entry hit = script == null ? null : script.matchEntry(apduHex);
        try {
            long now = System.currentTimeMillis();
            ApduHitLog.Entry record = hit == null
                    ? ApduHitLog.missed(now, apduHex)
                    : ApduHitLog.matched(now, apduHex, hit.line, hit.prefixHex, hit.responseHex);
            HceSimulationService.recordApduHit(this, record);
        } catch (Exception ignored) {
            // 方向 AC：記錄失敗不可影響 APDU 回應
        }
        if (hit == null) return SW_6D00;
        return ApduScript.hexToBytes(hit.responseHex);
    }

    @Override
    public void onDeactivated(int reason) {
    }
}
