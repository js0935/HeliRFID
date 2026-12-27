package com.helirfid;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 金鑰庫整庫匯出／匯入（zip）：
 *   匯出：profiles/*.json + 每個 profile 的 &lt;uid&gt;.mfd
 *   匯入：解壓回 profiles/（同名覆蓋、壞檔略過、檔名只取 basename 防 zip slip）
 * 純 Java，可單元測試。
 */
public final class ProfileArchive {

    private ProfileArchive() {}

    public static final String EXT = ".zip";

    /** 把 profiles 目錄打包成 zip（回傳 bytes） */
    public static byte[] exportZip(File profilesDir) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream zo = new ZipOutputStream(bo)) {
            File[] fs = profilesDir == null ? null : profilesDir.listFiles();
            if (fs != null) {
                for (File f : fs) {
                    if (!f.isFile() || !f.getName().endsWith(".json")) continue;
                    if (f.getName().endsWith(".backup.json")) continue;   // 備份檔不進整庫 zip
                    byte[] json = readFile(f);
                    zo.putNextEntry(new ZipEntry(f.getName()));
                    zo.write(json);
                    zo.closeEntry();

                    try {
                        CardProfile p = CardProfile.fromJson(new String(json, StandardCharsets.UTF_8));
                        if (p.dump != null && p.dump.length > 0 && p.uid != null && !p.uid.isEmpty()) {
                            zo.putNextEntry(new ZipEntry(p.uid + ".mfd"));
                            zo.write(p.dump);
                            zo.closeEntry();
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        return bo.toByteArray();
    }

    /** 匯出成檔案（給 FileProvider 分享） */
    public static void exportToFile(File profilesDir, File outFile) throws IOException {
        byte[] data = exportZip(profilesDir);
        try (FileOutputStream out = new FileOutputStream(outFile)) {
            out.write(data);
        }
    }

    /** 匯入 zip bytes；回傳成功匯入的 profile 數（同名覆蓋、壞檔略過） */
    public static int importZip(File profilesDir, byte[] zip) {
        if (profilesDir == null || zip == null || zip.length == 0) return 0;
        int n = 0;
        try (ZipInputStream zi = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String base = baseName(e.getName());
                if (base.isEmpty() || base.contains("..")) continue;
                byte[] data = readAll(zi);
                if (base.endsWith(".json")) {
                    try {
                        CardProfile.fromJson(new String(data, StandardCharsets.UTF_8));   // 驗證
                    } catch (Exception bad) {
                        continue;   // 壞檔略過
                    }
                    if (!profilesDir.exists()) profilesDir.mkdirs();
                    writeFile(new File(profilesDir, base), data);
                    n++;
                } else if (base.endsWith(".mfd")) {
                    // 保留 .mfd（ProfileStore 不讀，但方便使用者取出）
                    if (!profilesDir.exists()) profilesDir.mkdirs();
                    writeFile(new File(profilesDir, base), data);
                }
            }
        } catch (Exception ignored) {
            // 壞 zip 不丟例外
        }
        return n;
    }

    /** 匯入 zip 檔 */
    public static int importZipFile(File profilesDir, File zipFile) {
        try {
            return importZip(profilesDir, readFile(zipFile));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String baseName(String path) {
        if (path == null) return "";
        int i = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return i >= 0 ? path.substring(i + 1) : path;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int r;
        while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
        return bo.toByteArray();
    }

    private static byte[] readFile(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        }
    }

    private static void writeFile(File f, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(data);
        }
    }
}

