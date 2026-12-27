package com.helirfid;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/** 模組 3：卡片模擬（HCE NDEF Type 4 多筆記錄 + 自訂 AID / APDU 腳本） */
public class SimFragment extends Fragment {

    private RadioGroup rg;
    private EditText edit, editAid, editApdu;
    private TextView txtStatus;
    private LinearLayout recordsBox;
    private final List<NdefItem> items = new ArrayList<>();
    private long lastWrittenSeen = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_sim, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        rg = v.findViewById(R.id.rgSimType);
        edit = v.findViewById(R.id.editSimData);
        txtStatus = v.findViewById(R.id.txtSimStatus);
        recordsBox = v.findViewById(R.id.simRecords);
        editAid = v.findViewById(R.id.editSimAid);
        editApdu = v.findViewById(R.id.editSimApduScript);

        items.clear();
        items.addAll(HceNdefService.getItems(requireContext()));
        lastWrittenSeen = HceNdefService.getWrittenAt(requireContext());
        editAid.setText(HceNdefService.getCustomAid(requireContext()));
        editApdu.setText(HceNdefService.getApduScript(requireContext()));

        v.findViewById(R.id.btnSimAdd).setOnClickListener(x -> addRecord());
        v.findViewById(R.id.btnSimApply).setOnClickListener(x -> applyAll());
        v.findViewById(R.id.btnSimClear).setOnClickListener(x -> {
            items.clear();
            HceNdefService.clear(requireContext());
            renderRecords();
            txtStatus.setText("已清除模擬內容");
        });
        v.findViewById(R.id.btnSimApduSave).setOnClickListener(x -> saveApdu());

        renderRecords();
        refreshStatus();
    }

    @Override
    public void onResume() {
        super.onResume();
        long w = HceNdefService.getWrittenAt(requireContext());
        if (w > lastWrittenSeen) {
            lastWrittenSeen = w;
            items.clear();
            items.addAll(HceNdefService.getItems(requireContext()));
            renderRecords();
            txtStatus.setText("已被外部寫入（" + new java.text.SimpleDateFormat("HH:mm:ss",
                    java.util.Locale.US).format(new java.util.Date(w)) + "）→ 已更新記錄清單");
        } else {
            refreshStatus();
        }
    }

    private void refreshStatus() {
        byte[] ndef = HceNdefService.buildNdefBytes(items);
        long w = HceNdefService.getWrittenAt(requireContext());
        StringBuilder sb = new StringBuilder();
        sb.append("目前模擬：").append(items.size()).append(" 筆記錄（NDEF ").append(ndef.length).append(" bytes）");
        if (w > 0) sb.append(" · 最後外部寫入 ").append(new java.text.SimpleDateFormat("MM-dd HH:mm",
                java.util.Locale.US).format(new java.util.Date(w)));
        txtStatus.setText(sb.toString());
    }

    private void addRecord() {
        String d = edit.getText().toString().trim();
        if (d.isEmpty()) {
            Toast.makeText(requireContext(), "請輸入內容", Toast.LENGTH_SHORT).show();
            return;
        }
        items.add(new NdefItem(currentType(), d));
        edit.setText("");
        renderRecords();
        refreshStatus();
    }

    private void applyAll() {
        if (items.isEmpty()) {
            Toast.makeText(requireContext(), "先新增至少一筆記錄", Toast.LENGTH_SHORT).show();
            return;
        }
        HceNdefService.applyItems(requireContext(), items);
        renderRecords();
        refreshStatus();
        Toast.makeText(requireContext(), "已套用 " + items.size() + " 筆記錄", Toast.LENGTH_SHORT).show();
    }

    private void saveApdu() {
        String aid = editAid.getText().toString().replaceAll("[^0-9A-Fa-f]", "").toUpperCase(java.util.Locale.US);
        String script = editApdu.getText().toString();
        ApduScript parsed = ApduScript.parse(script);
        HceNdefService.setCustomAid(requireContext(), aid);
        HceNdefService.setApduScript(requireContext(), script);

        StringBuilder sb = new StringBuilder();
        sb.append("APDU 腳本已儲存：").append(parsed.size()).append(" 條規則");
        if (!aid.isEmpty() && aid.length() % 2 == 0) {
            boolean reg = registerAid(aid);
            sb.append(" · AID ").append(aid).append(reg ? " 已註冊" : "（動態註冊失敗，僅能用預設 AID A0000002471001）");
        }
        txtStatus.setText(sb.toString());
        Toast.makeText(requireContext(), "已儲存 APDU 腳本", Toast.LENGTH_SHORT).show();
    }

    /** 嘗試用 CardEmulation 動態註冊自訂 AID（API 21+，category=other） */
    private boolean registerAid(String aidHex) {
        try {
            android.nfc.NfcAdapter adapter = android.nfc.NfcAdapter.getDefaultAdapter(requireContext());
            if (adapter == null) return false;
            android.nfc.cardemulation.CardEmulation ce = android.nfc.cardemulation.CardEmulation.getInstance(adapter);
            android.content.ComponentName cn = new android.content.ComponentName(requireContext(), HceApduService.class);
            java.util.List<String> aids = new java.util.ArrayList<>();
            aids.add(aidHex);
            return ce.registerAidsForService(cn, "other", aids);
        } catch (Exception e) {
            return false;
        }
    }

    private int currentType() {
        int id = rg.getCheckedRadioButtonId();
        if (id == R.id.rbSimUrl) return NdefItem.TYPE_URL;
        if (id == R.id.rbSimPhone) return NdefItem.TYPE_PHONE;
        if (id == R.id.rbSimSms) return NdefItem.TYPE_SMS;
        return NdefItem.TYPE_TEXT;
    }

    private void renderRecords() {
        recordsBox.removeAllViews();
        if (items.isEmpty()) {
            TextView tv = new TextView(requireContext());
            tv.setText("（尚無記錄）");
            recordsBox.addView(tv);
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            NdefItem it = items.get(i);
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);

            TextView tv = new TextView(requireContext());
            tv.setText((i + 1) + ". " + it.typeName() + "：" + it.value);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(tv);

            row.addView(smallBtn("↑", x -> move(idx, -1)));
            row.addView(smallBtn("↓", x -> move(idx, 1)));
            row.addView(smallBtn("✕", x -> {
                items.remove(idx);
                renderRecords();
                refreshStatus();
            }));
            recordsBox.addView(row);
        }
    }

    private Button smallBtn(String label, View.OnClickListener l) {
        Button b = new Button(requireContext());
        b.setText(label);
        b.setMinimumWidth(0);
        b.setPadding(8, 0, 8, 0);
        b.setOnClickListener(l);
        return b;
    }

    private void move(int idx, int delta) {
        int to = idx + delta;
        if (to < 0 || to >= items.size()) return;
        NdefItem tmp = items.get(idx);
        items.set(idx, items.get(to));
        items.set(to, tmp);
        renderRecords();
        refreshStatus();
    }
}
