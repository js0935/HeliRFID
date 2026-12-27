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
                        | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V
                        | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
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
        try {
            android.nfc.tech.NfcA a = android.nfc.tech.NfcA.get(tag);
            if (a != null) {
                sb.append("ATQA           : ").append(NfcUid.hex(a.getAtqa())).append('\n');
                sb.append("SAK            : ").append(String.format("%02X", a.getSak())).append('\n');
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
        requireActivity().runOnUiThread(() -> txtResult.setText(sb.toString()));
    }
}
