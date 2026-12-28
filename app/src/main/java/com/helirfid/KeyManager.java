/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.0.1
 */
package com.helirfid;

import android.content.Context;
import android.os.Environment;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class KeyManager {

    private static final String KEY_DIR = "HeliRFID/keys";

    public static File getKeyDir(Context context) {
        File dir = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS), KEY_DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static List<String> getKeyFileNames(Context context) {
        List<String> names = new ArrayList<>();
        File[] files = getKeyDir(context).listFiles((d, name) -> name.endsWith(".keys"));
        if (files != null) {
            for (File f : files) {
                names.add(f.getName());
            }
        }
        return names;
    }

    /**
     * 方向 AP：讀取 .keys 檔並回傳解析統計（與 KeyDictionary.parseKeysTextStats 同一規則：
     * 支援 `#`／`//` 註解、空白逗號分號分隔、大寫去重、略過無效 token 並計數）。
     */
    public static KeyDictionary.ParseStats loadKeysStats(Context context, String fileName) {
        List<String> lines = new ArrayList<>();
        File file = new File(getKeyDir(context), fileName);
        if (file.exists()) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) lines.add(line);
            } catch (IOException e) {
                LogUtil.e("KeyManager", "Load failed: " + e.getMessage());
            }
        }
        return KeyDictionary.parseKeysTextStats(String.join("\n", lines));
    }

    public static List<byte[]> loadKeys(Context context, String fileName) {
        List<byte[]> keys = new ArrayList<>();
        for (String hex : loadKeysStats(context, fileName).keys) {
            byte[] key = KeyCandidates.hexToBytes(hex);
            if (key != null) keys.add(key);
        }
        return keys;
    }

    public static boolean saveKeys(Context context, String fileName, List<String> keyHexLines) {
        File file = new File(getKeyDir(context), fileName);
        try (FileWriter fw = new FileWriter(file)) {
            fw.write("# HeliRFID Key File\n");
            fw.write("# Format: one 6-byte key per line, hex (12 chars), spaces ignored\n");
            fw.write("# Lines starting with # are comments\n\n");
            for (String line : keyHexLines) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    String clean = line.replace(" ", "").toUpperCase();
                    if (clean.length() == 12) {
                        fw.write(clean + "\n");
                    }
                }
            }
            return true;
        } catch (IOException e) {
            LogUtil.e("KeyManager", "Save failed: " + e.getMessage());
            return false;
        }
    }

    public static boolean deleteKeyFile(Context context, String fileName) {
        File file = new File(getKeyDir(context), fileName);
        return file.delete();
    }

    /** Find key files whose name starts with the given UID prefix (e.g. "A1B2C3D4") */
    public static List<String> getUidPrefixFiles(Context context, String uidHex) {
        List<String> matches = new ArrayList<>();
        if (uidHex == null || uidHex.length() < 4) return matches;
        String prefix = uidHex.substring(0, 4).toUpperCase();
        File[] files = getKeyDir(context).listFiles((d, name) -> name.endsWith(".keys"));
        if (files != null) {
            for (File f : files) {
                if (f.getName().toUpperCase().startsWith(prefix)) {
                    matches.add(f.getName());
                }
            }
        }
        return matches;
    }

    /** Load keys from all files matching the given UID prefix */
    public static List<byte[]> findKeysByUid(Context context, String uidHex) {
        List<byte[]> allKeys = new ArrayList<>();
        List<String> files = getUidPrefixFiles(context, uidHex);
        for (String fileName : files) {
            allKeys.addAll(loadKeys(context, fileName));
        }
        return allKeys;
    }

    // ── M1T auto_keys（<uid小寫>.key.mfd）──────────────────

    /** 找 M1T auto_keys 規則的 mfd：Downloads/HeliRFID/auto_keys 或 Downloads/auto_keys 底下 */
    public static File findAutoKeyMfd(Context context, String uidHex) {
        if (uidHex == null) return null;
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File[] dirs = {new File(dl, "HeliRFID/auto_keys"), new File(dl, "auto_keys")};
        for (File dir : dirs) {
            File[] files = dir.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (f.isFile() && KeyDictionary.matchesAutoKeyName(f.getName(), uidHex)) return f;
            }
        }
        return null;
    }

    /** 讀 auto_keys mfd 並轉成金鑰清單（給字典測試用） */
    public static List<String> loadAutoKeys(Context context, String uidHex) {
        List<String> out = new ArrayList<>();
        File f = findAutoKeyMfd(context, uidHex);
        if (f == null) return out;
        try {
            byte[] raw = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int off = 0, n;
                while (off < raw.length && (n = in.read(raw, off, raw.length - off)) > 0) off += n;
            }
            out.addAll(KeyDictionary.parseMfd(raw));
        } catch (Exception ignored) {
        }
        return out;
    }

    /** 讀內建 known keys 清單（res/raw/keys_known.txt，約 600 把常見 MIFARE Classic 金鑰） */
    public static List<String> loadKnownKeys(Context context) {
        List<String> out = new ArrayList<>();
        if (context == null) return out;
        try (java.io.InputStream in = context.getResources().openRawResource(R.raw.keys_known)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            out.addAll(KeyDictionary.parseKeysText(new String(bo.toByteArray(), "UTF-8")));
        } catch (Exception ignored) {
        }
        return out;
    }
}
