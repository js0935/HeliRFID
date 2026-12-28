package com.helirfid;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.nfc.Tag;
import android.widget.CheckBox;
import android.widget.EditText;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 共用寫回卡片流程（KeyManagementActivity / DumpEditorActivity 共用）：
 * 差異預覽 → 確認框（可勾含 sector trailer）→ trailer 二次確認（UID 或 WRITE TRAILER）
 * → 寫前備份存金鑰庫備份槽 → CardWriter.write（讀回驗證）→ 失敗詢問備份還原 → 以備份 dump 還原。
 *
 * 純邏輯（sectorsForBlocks / 訊息組裝 / trailer 確認比對 / 備份 profile）抽成 static 方便單元測試；
 * 實際 NFC I/O 在 CardWriter，UI 由 Listener 介面回呼。
 */
public class WriteBackFlow {

    public static final String TRAILER_TOKEN = "WRITE TRAILER";
    public static final int DIFF_PREVIEW_LIMIT = 20;

    /** Activity／UI 回呼（兩個 Activity 各自接到自己的按鈕、進度條、狀態列） */
    public interface Listener {
        Activity activity();
        ProfileStore profileStore();
        AtomicBoolean cancelFlag();
        void runOnUi(Runnable r);
        void setWriting(boolean busy);
        void progress(String msg, int percent);
        void status(String msg);
        void toast(String msg, boolean longToast);
    }

    private final Listener l;
    private String writeUid = "";
    private volatile CardWriter.Backup preWriteBackup;

    public WriteBackFlow(Listener listener) {
        this.l = listener;
    }

    public String writeUid() {
        return writeUid;
    }

    // ── 純邏輯（可單元測試）────────────────────────────

    /** block 數 → 扇區數：1K（64 blocks）→ 16；4K（256 blocks）→ 40；其他回 -1（不支援） */
    public static int sectorsForBlocks(int blockCount) {
        if (blockCount == 64) return 16;
        if (blockCount == 256) return 40;
        return -1;
    }

    /** 寫回確認框訊息（會覆蓋 N 個 block + 含 trailer 再加 M 個 + 差異預覽） */
    public static String buildConfirmMessage(int opCount, int extra, String diffText) {
        return "會覆蓋卡片內容（共 " + opCount + " 個 block），無法復原。"
                + (extra > 0 ? "\n（含 trailer 會再加 " + extra + " 個 block）" : "")
                + "\n\n差異預覽：\n" + diffText;
    }

    /** trailer 二次確認：輸入需等於卡片 UID 或 WRITE TRAILER（忽略大小寫與前後空白） */
    public static boolean trailerConfirmOk(String input, String uid) {
        if (input == null) return false;
        String in = input.trim();
        if (in.equalsIgnoreCase(TRAILER_TOKEN)) return true;
        return uid != null && !uid.isEmpty() && in.equalsIgnoreCase(uid);
    }

    /** 差異預覽文字：WriteDiff.describe + 讀不到扇區的提醒 */
    public static String formatDiffPreview(WriteDiff.Diff diff, int blocksRead, int sectorsSkipped) {
        StringBuilder sb = new StringBuilder(WriteDiff.describe(diff, DIFF_PREVIEW_LIMIT));
        if (blocksRead > 0 && sectorsSkipped > 0) {
            sb.append("\n（有 ").append(sectorsSkipped).append(" 個扇區讀不到，其 block 差異可能不準）");
        }
        return sb.toString();
    }

    /** 寫前備份 profile（<uid>.backup.json 用）：備份 dump + 每扇區 keyA/keyB */
    public static CardProfile backupProfile(String uid, int sectors, int blocks,
                                            String[] ka, String[] kb, byte[] backupDump) {
        CardProfile bp = new CardProfile(uid, sectors, blocks);
        bp.putDump(backupDump);
        for (int s = 0; s < sectors; s++) {
            bp.putKey(s, ka != null && s < ka.length ? ka[s] : null,
                    kb != null && s < kb.length ? kb[s] : null);
        }
        return bp;
    }

    /** 寫入結果狀態文字 */
    public static String formatWriteOutcome(CardWriter.Backup bk, CardWriter.Result r) {
        return r.ok ? (bk.message + "；" + r.message)
                : ("寫入失敗（" + r.code + "）：" + r.message);
    }

    /** 是否詢問備份還原：失敗、非取消、且備份有讀到 block */
    public static boolean shouldOfferRestore(CardWriter.Result r, CardWriter.Backup bk) {
        return r != null && bk != null && !r.ok && !r.cancelled
                && bk.dump != null && bk.blocksRead > 0;
    }

    /** 還原詢問對話框訊息 */
    public static String restorePromptMessage(CardWriter.Backup bk, boolean includeTrailer) {
        return bk.message + "\n\n會用備份的 block 寫回卡片（"
                + (includeTrailer ? "含 trailer" : "不含 trailer") + "）";
    }

    /** 還原結果狀態文字 */
    public static String formatRestoreOutcome(CardWriter.Result rr) {
        return rr.ok ? ("還原完成：" + rr.message) : ("還原失敗（" + rr.code + "）：" + rr.message);
    }

    // ── 流程 ─────────────────────────────────────────

    /**
     * 開始寫回：用「目前編輯中的 dump」建 no-trailer / with-trailer 計畫，
     * 背景讀卡（備份＋差異預覽）→ 跳確認框。
     * 回傳 false 表示沒有可寫的 block（已 Toast「沒有可寫的 block（缺金鑰）」）。
     */
    public boolean start(final Tag tag, final String uid, final byte[] dump,
                         final int sectors, final int blocks,
                         final String[] ka, final String[] kb) {
        final WritePlan.Plan noTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, false);
        final WritePlan.Plan withTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, true);
        final int extra = withTrailer.ops.size() - noTrailer.ops.size();
        if (noTrailer.ops.isEmpty()) {
            l.toast("沒有可寫的 block（缺金鑰）", false);
            return false;
        }
        writeUid = uid == null ? "" : uid;
        l.cancelFlag().set(false);
        l.setWriting(true);
        l.progress("讀取卡片內容以計算差異…", 0);
        new Thread(() -> {
            final CardWriter.Backup bk;
            final String diffText;
            try {
                bk = CardWriter.backup(tag, sectors, blocks, ka, kb, l.cancelFlag(),
                        m -> l.progress("讀取：" + m, -1));
                if (l.cancelFlag().get()) {
                    // 讀卡途中按取消：不跳確認框、不留半套備份
                    preWriteBackup = null;
                    l.setWriting(false);
                    l.runOnUi(() -> {
                        l.status("已取消讀取卡片內容");
                        l.toast("已取消", false);
                    });
                    return;
                }
                preWriteBackup = bk;
                WriteDiff.Diff diff = WriteDiff.compute(bk.blocksRead > 0 ? bk.dump : null, noTrailer);
                diffText = formatDiffPreview(diff, bk.blocksRead, bk.sectorsSkipped);
            } catch (Exception e) {
                preWriteBackup = null;
                l.setWriting(false);
                final String err = e.getMessage() != null ? e.getMessage() : e.toString();
                l.runOnUi(() -> {
                    l.status("讀取卡片失敗：" + err);
                    l.toast("讀取卡片失敗", true);
                });
                return;
            }
            l.setWriting(false);
            l.runOnUi(() -> showConfirmDialog(tag, dump, sectors, blocks, ka, kb,
                    noTrailer.ops.size(), extra, diffText));
        }).start();
        return true;
    }

    private void showConfirmDialog(final Tag tag, final byte[] dump, final int sectors, final int blocks,
                                   final String[] ka, final String[] kb,
                                   final int opCount, final int extra, final String diffText) {
        if (l.activity().isFinishing() || l.activity().isDestroyed()) {
            preWriteBackup = null;
            return;
        }
        final CheckBox cbTrailer = new CheckBox(l.activity());
        cbTrailer.setText("含 sector trailer（key / access bits，風險高）");
        new AlertDialog.Builder(l.activity())
                .setTitle("寫回卡片？")
                .setMessage(buildConfirmMessage(opCount, extra, diffText))
                .setView(cbTrailer)
                .setPositiveButton("寫入", (d, w) -> {
                    if (cbTrailer.isChecked()) {
                        confirmTrailerThenWrite(tag, dump, sectors, blocks, ka, kb);
                    } else {
                        runWrite(tag, dump, sectors, blocks, ka, kb, false);
                    }
                })
                .setNegativeButton("取消", (d, w) -> preWriteBackup = null)
                .show();
    }

    /** 勾了「含 sector trailer」→ 二次確認：輸入卡片 UID 或 WRITE TRAILER */
    private void confirmTrailerThenWrite(final Tag tag, final byte[] dump, final int sectors, final int blocks,
                                         final String[] ka, final String[] kb) {
        final String uid = writeUid;
        final EditText ed = new EditText(l.activity());
        ed.setHint("UID 或 WRITE TRAILER");
        ed.setTypeface(Typeface.MONOSPACE);
        new AlertDialog.Builder(l.activity())
                .setTitle("寫入 trailer 二次確認")
                .setMessage("將覆蓋 sector trailer（key / access bits），可能導致卡片無法再讀取。\n\n"
                        + "請輸入卡片 UID（" + uid + "）或輸入 WRITE TRAILER 才能繼續。")
                .setView(ed)
                .setPositiveButton("繼續", (d, w) -> {
                    if (trailerConfirmOk(ed.getText().toString(), uid)) {
                        runWrite(tag, dump, sectors, blocks, ka, kb, true);
                    } else {
                        l.toast("輸入不符，已取消", false);
                        preWriteBackup = null;
                    }
                })
                .setNegativeButton("取消", (d, w) -> preWriteBackup = null)
                .show();
    }

    public void runWrite(final Tag tag, final byte[] dump, final int sectors, final int blocks,
                         final String[] ka, final String[] kb, final boolean includeTrailer) {
        l.cancelFlag().set(false);
        l.setWriting(true);
        l.progress("寫回卡片中…" + (includeTrailer ? "（含 trailer）" : "（不含 trailer）"), 0);
        new Thread(() -> {
            try {
                // 1) 寫前備份（沿用確認前那次讀取；沒有才重讀）
                CardWriter.Backup cached = preWriteBackup;
                preWriteBackup = null;
                final CardWriter.Backup bk = cached != null ? cached
                        : CardWriter.backup(tag, sectors, blocks, ka, kb, l.cancelFlag(),
                        m -> l.progress("備份：" + m, -1));
                if (bk.dump != null && bk.blocksRead > 0 && l.profileStore() != null) {
                    l.profileStore().saveBackup(backupProfile(writeUid, sectors, blocks, ka, kb, bk.dump));
                }
                final String backupMsg = bk.message;
                l.progress(backupMsg, -1);

                // 2) 寫入 + 讀回驗證
                final CardWriter.Result r = CardWriter.write(tag, dump, sectors, blocks, ka, kb, includeTrailer,
                        l.cancelFlag(), m -> l.progress("寫入：" + m, -1));
                final String out = formatWriteOutcome(bk, r);
                l.setWriting(false);
                l.runOnUi(() -> {
                    l.status(out);
                    l.toast(r.ok ? "寫入完成" : "寫入有問題：" + r.code, true);
                    if (shouldOfferRestore(r, bk)) {
                        askRestore(tag, bk, sectors, blocks, ka, kb, includeTrailer);
                    }
                });
            } catch (Exception e) {
                preWriteBackup = null;
                l.setWriting(false);
                final String err = e.getMessage() != null ? e.getMessage() : e.toString();
                l.runOnUi(() -> {
                    l.status("寫入失敗：" + err);
                    l.toast("寫入失敗", true);
                });
            }
        }).start();
    }

    private void askRestore(final Tag tag, final CardWriter.Backup bk, final int sectors, final int blocks,
                            final String[] ka, final String[] kb, final boolean includeTrailer) {
        if (l.activity().isFinishing() || l.activity().isDestroyed()) return;
        new AlertDialog.Builder(l.activity())
                .setTitle("要用備份還原嗎？")
                .setMessage(restorePromptMessage(bk, includeTrailer))
                .setPositiveButton("還原", (d, w) -> runRestore(tag, bk.dump, sectors, blocks, ka, kb, includeTrailer))
                .setNegativeButton("不用", null)
                .show();
    }

    public void runRestore(final Tag tag, final byte[] backupDump, final int sectors, final int blocks,
                           final String[] ka, final String[] kb, final boolean includeTrailer) {
        l.cancelFlag().set(false);
        l.setWriting(true);
        l.progress("還原中…", 0);
        new Thread(() -> {
            try {
                final CardWriter.Result rr = CardWriter.write(tag, backupDump, sectors, blocks, ka, kb, includeTrailer,
                        l.cancelFlag(), m -> l.progress("還原：" + m, -1));
                l.setWriting(false);
                final String out = formatRestoreOutcome(rr);
                l.runOnUi(() -> {
                    l.status(out);
                    l.toast(rr.ok ? "還原完成" : "還原失敗：" + rr.code, true);
                });
            } catch (Exception e) {
                l.setWriting(false);
                final String err = e.getMessage() != null ? e.getMessage() : e.toString();
                l.runOnUi(() -> {
                    l.status("還原失敗：" + err);
                    l.toast("還原失敗", true);
                });
            }
        }).start();
    }
}
