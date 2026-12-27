package com.helirfid;

import android.nfc.Tag;
import android.nfc.tech.MifareClassic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 寫卡（Android NFC I/O）：
 * 依 WritePlan 逐扇區用已知 key 認證 → writeBlock → 讀回驗證。
 * 預設跳過 sector trailer；只有 includeTrailer=true 才寫（UI 會再確認一次）。
 *
 * 注意：硬體 I/O 無法單元測試（需真卡）；純邏輯在 WritePlan 有單元測試。
 */
public class CardWriter {

    public interface Progress { void onProgress(String msg); }

    public static class Result {
        public boolean ok;
        public boolean cancelled;
        public int total;
        public int written;
        public int verified;
        public int mismatches;
        public List<Integer> mismatchBlocks = new ArrayList<>();
        public String code = "";
        public String message = "";
    }

    private static boolean cancelled(AtomicBoolean c) {
        return c != null && c.get();
    }

    private static Result cancelledResult(Result r) {
        r.cancelled = true;
        r.code = "CANCELLED";
        r.message = "使用者取消（已寫 " + r.written + "/" + r.total + " block）";
        return r;
    }

    public static Result write(Tag tag, byte[] dump, int sectorCount, int blockCount,
                               String[] keyA, String[] keyB, boolean includeTrailer,
                               AtomicBoolean cancel, Progress p) {
        Result r = new Result();
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null) {
            r.code = "NOT_CLASSIC";
            r.message = "這張卡不是 MIFARE Classic";
            return r;
        }
        byte[] uid = tag.getId();
        if (uid == null || uid.length == 0) {
            r.code = "NO_UID";
            r.message = "讀不到 UID";
            return r;
        }
        WritePlan.Plan plan = WritePlan.build(dump, sectorCount, blockCount, keyA, keyB, includeTrailer);
        r.total = plan.ops.size();
        if (r.total == 0) {
            r.code = "NO_OPS";
            r.message = "沒有可寫的 block（缺金鑰或 dump 為空）";
            return r;
        }

        try {
            mfc.connect();
            int authSector = -1;
            boolean authKeyA = true;
            String authKeyHex = null;

            for (int i = 0; i < plan.ops.size(); i++) {
                if (cancelled(cancel)) return cancelledResult(r);
                WritePlan.BlockOp op = plan.ops.get(i);

                // 需要時重新認證（換扇區或換 key）
                if (op.sector != authSector || op.keyA != authKeyA
                        || authKeyHex == null || !authKeyHex.equals(op.keyHex)) {
                    byte[] k = NfcUid.fromHex(op.keyHex);
                    boolean ok = op.keyA
                            ? mfc.authenticateSectorWithKeyA(op.sector, k)
                            : mfc.authenticateSectorWithKeyB(op.sector, k);
                    if (!ok) {
                        r.code = "AUTH_FAILED";
                        r.message = "扇區 " + op.sector + " 認證失敗（key " + op.keyHex + "）";
                        return r;
                    }
                    authSector = op.sector;
                    authKeyA = op.keyA;
                    authKeyHex = op.keyHex;
                }

                if (p != null) p.onProgress("寫入 block " + op.block + "（" + (i + 1) + "/" + r.total + "）");
                try {
                    mfc.writeBlock(op.block, op.data);
                } catch (Exception we) {
                    r.code = "WRITE_FAILED";
                    r.message = "block " + op.block + " 寫入失敗：" + we.getMessage();
                    return r;
                }
                r.written++;

                if (cancelled(cancel)) return cancelledResult(r);
            }

            // 寫後驗證：讀回比對
            for (WritePlan.BlockOp op : plan.ops) {
                if (cancelled(cancel)) return cancelledResult(r);
                if (p != null) p.onProgress("驗證 block " + op.block);
                byte[] back;
                try {
                    back = mfc.readBlock(op.block);
                } catch (Exception re) {
                    r.mismatchBlocks.add(op.block);
                    continue;
                }
                r.verified++;
                if (back == null || back.length < 16) {
                    r.mismatchBlocks.add(op.block);
                    continue;
                }
                boolean same = true;
                for (int k = 0; k < 16; k++) {
                    if (back[k] != op.data[k]) {
                        same = false;
                        break;
                    }
                }
                if (!same) r.mismatchBlocks.add(op.block);
            }
            r.mismatches = r.mismatchBlocks.size();
            if (r.mismatches == 0) {
                r.ok = true;
                r.code = "OK";
                r.message = "寫入完成：已寫 " + r.written + "/" + r.total + " block，驗證全部一致";
            } else {
                r.code = "VERIFY_MISMATCH";
                r.message = "寫入 " + r.written + "/" + r.total + " block，但有 " + r.mismatches
                        + " 個 block 驗證不一致：" + r.mismatchBlocks;
            }
            return r;
        } catch (Exception e) {
            r.code = "ERROR";
            r.message = "錯誤：" + e.getMessage();
            return r;
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
    }
}
