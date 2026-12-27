package com.helirfid;

import android.nfc.Tag;
import android.nfc.tech.MifareClassic;

import java.util.ArrayList;
import java.util.List;

/** 金鑰字典測試：對每個扇區試字典裡的 key A / key B，成功就讀出整個扇區進 dump */
public class KeyTester {

    public static class Found {
        public int sector;
        public String keyA;
        public String keyB;
    }

    public static class Result {
        public boolean isMifareClassic;
        public String uid;
        public int sectorCount;
        public int blockCount;
        public List<Found> found = new ArrayList<>();
        public byte[] dump;
        public int triedKeys;
        public long elapsedMs;
    }

    public interface Progress { void onProgress(String msg); }

    public static Result test(Tag tag, List<String> keys, Progress p) {
        Result r = new Result();
        r.uid = NfcUid.hex(tag.getId());
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null) { r.isMifareClassic = false; return r; }
        r.isMifareClassic = true;
        long t0 = System.currentTimeMillis();
        try {
            mfc.connect();
            r.sectorCount = mfc.getSectorCount();
            r.blockCount = mfc.getBlockCount();
            r.dump = new byte[r.blockCount * 16];

            for (int s = 0; s < r.sectorCount; s++) {
                Found f = new Found();
                f.sector = s;
                for (String kHex : keys) {
                    byte[] k = NfcUid.fromHex(kHex);
                    if (k.length != 6) continue;
                    r.triedKeys++;
                    boolean okA = false;
                    try { okA = mfc.authenticateSectorWithKeyA(s, k); } catch (Exception ignored) {}
                    if (okA) {
                        f.keyA = kHex;
                    } else {
                        try {
                            if (mfc.authenticateSectorWithKeyB(s, k)) f.keyB = kHex;
                        } catch (Exception ignored) {}
                    }
                    if (f.keyA != null || f.keyB != null) break;
                }
                if (f.keyA != null || f.keyB != null) {
                    r.found.add(f);
                    try {
                        int first = mfc.sectorToBlock(s);
                        int blocks = mfc.getBlockCountInSector(s);
                        for (int i = 0; i < blocks; i++) {
                            int b = first + i;
                            byte[] data = mfc.readBlock(b);
                            if (data != null && data.length == 16) {
                                System.arraycopy(data, 0, r.dump, b * 16, 16);
                            }
                        }
                    } catch (Exception ignored) {}
                }
                if (p != null) p.onProgress("sector " + (s + 1) + "/" + r.sectorCount);
            }
        } catch (Exception ignored) {
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
        r.elapsedMs = System.currentTimeMillis() - t0;
        return r;
    }

    /** 用指定金鑰讀一個扇區並寫進 dump（nested attack 成功後用） */
    public static boolean readSectorWithKey(Tag tag, int sector, byte[] key, boolean keyA, byte[] dump) {
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null || dump == null) return false;
        try {
            mfc.connect();
            boolean ok = keyA
                    ? mfc.authenticateSectorWithKeyA(sector, key)
                    : mfc.authenticateSectorWithKeyB(sector, key);
            if (!ok) return false;
            int first = mfc.sectorToBlock(sector);
            int blocks = mfc.getBlockCountInSector(sector);
            for (int i = 0; i < blocks; i++) {
                int b = first + i;
                byte[] d = mfc.readBlock(b);
                if (d != null && d.length == 16 && (b + 1) * 16 <= dump.length) {
                    System.arraycopy(d, 0, dump, b * 16, 16);
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
    }
}
