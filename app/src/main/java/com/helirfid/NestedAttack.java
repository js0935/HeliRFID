package com.helirfid;

import android.nfc.Tag;
import android.nfc.tech.MifareClassic;

/**
 * Nested attack（用一把已知金鑰推同卡其他扇區的金鑰）。
 *
 * 目前完成：raw transceive 取 4-byte nonce（0x60 / 0x61）。
 * 待移植：PRNG 還原（Crypto1 LFSR 32-bit recovery）→ 產生候選金鑰 → 逐一認證。
 * 參考：mfoc / crapto1 / mfkey32（libnfc）、MIFARE Classic Tool 的 Java 實作。
 */
public class NestedAttack {

    public static class Result {
        public boolean ok;
        public String message = "";
        public int targetSector;
        public String keyA;
        public String keyB;
    }

    public static Result attack(Tag tag, int knownSector, byte[] knownKey, boolean keyA, int targetSector) {
        Result r = new Result();
        r.targetSector = targetSector;
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null) {
            r.message = "這張卡不是 MIFARE Classic";
            return r;
        }
        try {
            mfc.connect();
            boolean authed = keyA
                    ? mfc.authenticateSectorWithKeyA(knownSector, knownKey)
                    : mfc.authenticateSectorWithKeyB(knownSector, knownKey);
            if (!authed) {
                r.message = "已知金鑰認證失敗（sector " + knownSector + "）";
                return r;
            }
            byte[] nonce = requestNonce(mfc, targetSector, true);
            if (nonce == null) {
                r.message = "取不到 nonce（距離不穩／卡片為 EV1 或已鎖）";
                return r;
            }
            r.message = "已取得 nonce " + NfcUid.hex(nonce)
                    + "\nPRNG 還原（nested）尚未移植（下一階段：crapto1 lfsr_recovery32）";
            return r;
        } catch (Exception e) {
            r.message = "錯誤：" + e.getMessage();
            return r;
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
    }

    /** 送 0x60/0x61 + block 取 4-byte nonce（raw transceive） */
    public static byte[] requestNonce(MifareClassic mfc, int sector, boolean keyA) throws Exception {
        int block = mfc.sectorToBlock(sector);
        byte[] cmd = new byte[]{keyA ? (byte) 0x60 : (byte) 0x61, (byte) block};
        byte[] resp = mfc.transceive(cmd);
        if (resp == null || resp.length < 4) return null;
        return new byte[]{resp[0], resp[1], resp[2], resp[3]};
    }
}
