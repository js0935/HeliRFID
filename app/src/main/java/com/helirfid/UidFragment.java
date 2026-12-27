package com.helirfid;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/** 模組 1：讀卡號（UID / ATQA / SAK / 技術 / 多格式轉換） */
public class UidFragment extends Fragment {

    private TextView txtResult;
    private Button btnScan;
    private NfcAdapter nfcAdapter;
    private boolean scanning = false;
    private String lastUid = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_uid, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        txtResult = v.findViewById(R.id.txtUidResult);
        btnScan = v.findViewById(R.id.btnUidScan);
        nfcAdapter = NfcAdapter.getDefaultAdapter(requireContext());

        btnScan.setOnClickListener(x -> {
            scanning = !scanning;
            btnScan.setText(scanning ? R.string.uid_stop : R.string.uid_scan);
            if (scanning) startScan(); else stopScan();
        });

        v.findViewById(R.id.btnUidCopy).setOnClickListener(x -> {
            if (lastUid.isEmpty()) return;
            ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("UID", lastUid));
            Toast.makeText(requireContext(), "已複製 UID", Toast.LENGTH_SHORT).show();
        });
    }

    private void startScan() {
        if (nfcAdapter == null) {
            Toast.makeText(requireContext(), "此裝置不支援 NFC", Toast.LENGTH_SHORT).show();
            scanning = false;
            btnScan.setText(R.string.uid_scan);
            return;
        }
        nfcAdapter.enableReaderMode(requireActivity(),
                this::onTag,
                NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                        | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V,
                null);
    }

    private void stopScan() {
        if (nfcAdapter != null) nfcAdapter.disableReaderMode(requireActivity());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (scanning) startScan();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopScan();
    }

    private void onTag(Tag tag) {
        byte[] id = tag.getId();
        lastUid = NfcUid.hex(id);
        StringBuilder sb = new StringBuilder();
        sb.append(NfcUid.describe(id));
        sb.append('\n');
        // ATQA / SAK 在 NfcA 裡
        int atqa = 0;
        int sak = -1;
        try {
            android.nfc.tech.NfcA a = android.nfc.tech.NfcA.get(tag);
            if (a != null) {
                atqa = TagExtra.atqaInt(a.getAtqa());
                sak = a.getSak() & 0xFF;
                sb.append("ATQA           : ").append(NfcUid.hex(a.getAtqa())).append('\n');
                sb.append("SAK            : ").append(String.format("%02X", sak)).append('\n');
            }
        } catch (Exception ignored) {}
        sb.append("技術           : ");
        for (String t : tag.getTechList()) sb.append(t.substring(t.lastIndexOf('.') + 1)).append(' ');
        sb.append('\n');

        boolean isClassic = android.nfc.tech.MifareClassic.get(tag) != null;
        sb.append("MIFARE Classic : ").append(isClassic ? "是" : "否").append('\n');
        if (isClassic) {
            try {
                android.nfc.tech.MifareClassic m = android.nfc.tech.MifareClassic.get(tag);
                sb.append("記憶體         : ").append(m.getSize()).append(" bytes（")
                        .append(m.getSectorCount()).append(" 扇區 / ").append(m.getBlockCount()).append(" block）\n");
            } catch (Exception ignored) {}
        }

        appendNdef(tag, sb);
        appendUltralight(tag, id, atqa, sak, sb);

        requireActivity().runOnUiThread(() -> txtResult.setText(sb.toString()));
    }

    /** NDEF 記錄（text 語言碼＋內容 / URI 前綴還原 / 其他 TNF 顯示 hex） */
    private void appendNdef(Tag tag, StringBuilder sb) {
        try {
            android.nfc.tech.Ndef nd = android.nfc.tech.Ndef.get(tag);
            if (nd == null) return;
            android.nfc.NdefMessage m = nd.getNdefMessage();
            sb.append("NDEF           : ");
            if (m == null) {
                sb.append("（無記錄）\n");
                return;
            }
            sb.append(m.getRecords().length).append(" 筆\n");
            java.util.List<NdefDecode.Record> recs = NdefDecode.decode(m.toByteArray());
            sb.append(NdefDecode.describe(recs)).append('\n');
        } catch (Exception e) {
            sb.append("NDEF           : 讀取失敗（")
                    .append(e.getClass().getSimpleName()).append("）\n");
        }
    }

    /** MifareUltralight / NTAG：卡型、page 數、前 16 pages */
    private void appendUltralight(Tag tag, byte[] id, int atqa, int sak, StringBuilder sb) {
        try {
            android.nfc.tech.MifareUltralight ul = android.nfc.tech.MifareUltralight.get(tag);
            if (ul == null) return;
            int uidLen = id == null ? 0 : id.length;
            int ulType = ul.getType();
            String kind = TagExtra.ultralightKind(atqa, sak, ulType, uidLen);
            int guess = TagExtra.guessPageCount(atqa, sak, ulType, uidLen);
            sb.append("Ultralight 卡型 : ").append(kind).append('\n');
            sb.append("預估 page 數   : ").append(guess > 0 ? String.valueOf(guess) : "未知").append('\n');

            byte[] buf = new byte[16 * 4];
            int pagesRead = 0;
            try {
                ul.connect();
                for (int p = 0; p < 16; p += 4) {
                    byte[] d;
                    try {
                        d = ul.readPages(p);
                    } catch (Exception re) {
                        break;   // 超出頁數或讀取失敗 → 停止
                    }
                    if (d == null || d.length < 4) break;
                    int n = Math.min(4, d.length / 4);
                    for (int k = 0; k < n; k++) {
                        System.arraycopy(d, k * 4, buf, (p + k) * 4, 4);
                    }
                    pagesRead += n;
                    if (n < 4) break;
                }
            } catch (Exception ignored) {
            } finally {
                try { ul.close(); } catch (Exception ignored) {}
            }
            if (pagesRead > 0) {
                sb.append("Pages（前 ").append(pagesRead).append(" 頁）:\n");
                sb.append(TagExtra.formatPages(
                        java.util.Arrays.copyOf(buf, pagesRead * 4), 0)).append('\n');
            } else {
                sb.append("Pages          : 讀取失敗\n");
            }
        } catch (Exception ignored) {
            // 非 Ultralight 或讀取失敗 → 不影響其他資訊
        }
    }
}
