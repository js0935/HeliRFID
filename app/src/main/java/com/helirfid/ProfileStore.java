package com.helirfid;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 金鑰庫存取：filesDir/profiles/&lt;uid&gt;.json
 * （目錄用 File 傳入，方便單元測試用 temp 目錄）
 */
public class ProfileStore {

    private final File dir;

    public ProfileStore(File dir) {
        this.dir = dir;
    }

    public static ProfileStore forContext(Context ctx) {
        return new ProfileStore(new File(ctx.getFilesDir(), "profiles"));
    }

    public File dir() {
        return dir;
    }

    private File fileFor(String uid) {
        String u = uid == null ? "" : uid.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
        return new File(dir, u + ".json");
    }

    public List<CardProfile> list() {
        List<CardProfile> out = new ArrayList<>();
        File[] fs = dir.listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (!f.isFile() || !f.getName().endsWith(".json")) continue;
            if (f.getName().endsWith(".backup.json")) continue;   // 備份檔不算 profile
            try {
                out.add(CardProfile.fromJson(readText(f)));
            } catch (Exception ignored) {}
        }
        Collections.sort(out, new Comparator<CardProfile>() {
            @Override
            public int compare(CardProfile a, CardProfile b) {
                return Long.compare(b.updatedAt, a.updatedAt);
            }
        });
        return out;
    }

    public CardProfile load(String uid) {
        if (uid == null || uid.isEmpty()) return null;
        File f = fileFor(uid);
        if (!f.isFile()) return null;
        try {
            return CardProfile.fromJson(readText(f));
        } catch (Exception e) {
            return null;
        }
    }

    public boolean save(CardProfile p) {
        if (p == null || p.uid == null || p.uid.isEmpty()) return false;
        try {
            if (!dir.exists() && !dir.mkdirs()) return false;
            p.uid = p.uid.toUpperCase(Locale.US);
            if (p.createdAt == 0) p.createdAt = System.currentTimeMillis();
            p.updatedAt = System.currentTimeMillis();
            File f = fileFor(p.uid);
            byte[] data = p.toJson().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(data);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean delete(String uid) {
        File f = fileFor(uid);
        return f.isFile() && f.delete();
    }

    // ── 寫卡前備份（方向 Q）────────────────────────────

    private File backupFileFor(String uid) {
        String u = uid == null ? "" : uid.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
        return new File(dir, u + ".backup.json");
    }

    /** 存備份（<uid>.backup.json，只有一個備份槽，新備份覆蓋舊的） */
    public boolean saveBackup(CardProfile p) {
        if (p == null || p.uid == null || p.uid.isEmpty()) return false;
        try {
            if (!dir.exists() && !dir.mkdirs()) return false;
            p.uid = p.uid.toUpperCase(Locale.US);
            p.backup = true;
            p.backupAt = System.currentTimeMillis();
            p.updatedAt = p.backupAt;
            File f = backupFileFor(p.uid);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(p.toJson().getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public CardProfile loadBackup(String uid) {
        if (uid == null || uid.isEmpty()) return null;
        File f = backupFileFor(uid);
        if (!f.isFile()) return null;
        try {
            return CardProfile.fromJson(readText(f));
        } catch (Exception e) {
            return null;
        }
    }

    public boolean hasBackup(String uid) {
        return uid != null && !uid.isEmpty() && backupFileFor(uid).isFile();
    }

    public boolean deleteBackup(String uid) {
        File f = backupFileFor(uid);
        return f.isFile() && f.delete();
    }

    public int count() {
        File[] fs = dir.listFiles();
        if (fs == null) return 0;
        int n = 0;
        for (File f : fs) {
            if (f.isFile() && f.getName().endsWith(".json") && !f.getName().endsWith(".backup.json")) n++;
        }
        return n;
    }

    // ── Dump 編輯器「從金鑰庫載入」清單（方向 R，純邏輯可測）──────

    /** 有 dump 的 profile（dump 長度 >= 16 bytes），保持原順序 */
    public static List<CardProfile> profilesWithDump(List<CardProfile> all) {
        List<CardProfile> out = new ArrayList<>();
        if (all == null) return out;
        for (CardProfile p : all) {
            if (p != null && p.dump != null && p.dump.length >= 16) out.add(p);
        }
        return out;
    }

    /** 載入清單項目文字：UID · 卡型 · N 扇區 · K 把金鑰 · dump B bytes · 更新時間 */
    public static String formatDumpProfileLabel(CardProfile p) {
        if (p == null) return "";
        String uid = p.uid == null ? "" : p.uid;
        String type = (p.cardType == null || p.cardType.isEmpty()) ? "UNKNOWN" : p.cardType;
        int dumpBytes = p.dump == null ? 0 : p.dump.length;
        return uid + " · " + type + " · " + p.sectorCount + " 扇區 · " + p.keyCount()
                + " 把金鑰 · dump " + dumpBytes + " bytes · " + formatUpdatedAt(p.updatedAt);
    }

    /** 更新時間（yyyy-MM-dd HH:mm；沒有時間戳顯示「未更新」） */
    public static String formatUpdatedAt(long ms) {
        if (ms <= 0) return "未更新";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new java.util.Date(ms));
    }

    private static String readText(File f) throws Exception {
        byte[] buf = new byte[(int) f.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            int off = 0;
            while (off < buf.length) {
                int r = in.read(buf, off, buf.length - off);
                if (r < 0) break;
                off += r;
            }
        }
        return new String(buf, StandardCharsets.UTF_8);
    }
}
