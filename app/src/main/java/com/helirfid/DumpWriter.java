package com.helirfid;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** 匯出 .mfd dump / .keys 金鑰檔，並可用分享方式送給其他 App */
public final class DumpWriter {

    private DumpWriter() {}

    public static File writeDump(Context ctx, String uid, byte[] dump) throws Exception {
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) dir = ctx.getFilesDir();
        File f = new File(dir, (uid == null ? "card" : uid.toLowerCase()) + ".mfd");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(dump);
        }
        return f;
    }

    public static File writeKeys(Context ctx, String uid, List<String> keys) throws Exception {
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) dir = ctx.getFilesDir();
        File f = new File(dir, (uid == null ? "card" : uid.toLowerCase()) + ".keys");
        StringBuilder sb = new StringBuilder();
        for (String k : keys) sb.append(k).append('\n');
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public static void share(Context ctx, File f, String mime) {
        try {
            Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(mime);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(i, f.getName()));
        } catch (Exception ignored) {}
    }
}
