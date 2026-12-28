package com.helirfid;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.NfcA;
import android.nfc.tech.NfcB;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class HceActivity extends BaseNfcActivity {

    private static final String PREFS_NAME = "hce_profiles";
    private static final String KEY_COUNT = "profile_count";
    private static final String KEY_PREFIX = "profile_";
    private static final int MAX_PROFILES = 10;

    private TextView txtScanStatus, txtSimStatus;
    private EditText editCardName;
    private Button btnSave, btnStartSim, btnStopSim, btnDelete;
    private ListView listSavedCards;

    // ── 方向 B：自訂 AID / APDU 腳本 ────────────────────
    private EditText editHceAid, editHceApduScript, editHceApduTest;
    private Button btnHceApduTemplate, btnHceApduSave, btnHceApduTest, btnHceApduClearHit;
    private TextView txtHceApduStatus, txtHceApduTestResult, txtHceApduLastHit, txtHceApduRuleStats;

    private String lastScannedUid = "";
    private String lastScannedAtqa = "";
    private String lastScannedSak = "";
    private String lastScannedTech = "";

    private final List<HceCardProfile> profiles = new ArrayList<>();
    private ArrayAdapter<String> listAdapter;
    private final List<String> listDisplay = new ArrayList<>();

    private HceCardProfile selectedProfile;
    private boolean simulationActive;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hce);

        txtScanStatus = findViewById(R.id.txtHceScanStatus);
        txtSimStatus = findViewById(R.id.txtHceSimStatus);
        editCardName = findViewById(R.id.editHceCardName);
        btnSave = findViewById(R.id.btnHceSave);
        btnStartSim = findViewById(R.id.btnHceStart);
        btnStopSim = findViewById(R.id.btnHceStop);
        btnDelete = findViewById(R.id.btnHceDelete);
        listSavedCards = findViewById(R.id.listHceCards);

        btnSave.setEnabled(false);

        loadProfiles();
        listAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, listDisplay);
        listSavedCards.setAdapter(listAdapter);
        refreshList();

        btnSave.setOnClickListener(v -> saveCard());
        btnStartSim.setOnClickListener(v -> startSimulation());
        btnStopSim.setOnClickListener(v -> stopSimulation());

        btnDelete.setOnClickListener(v -> deleteSelectedCard());

        listSavedCards.setOnItemClickListener((parent, view, position, id) -> {
            if (position < profiles.size()) {
                selectedProfile = profiles.get(position);
                btnDelete.setEnabled(true);
                txtSimStatus.setText("已選擇: " + selectedProfile.getName()
                        + "\nUID: " + selectedProfile.getUid()
                        + "\n按「啟動模擬」開始模擬");
            }
        });

        loadActiveSimState();

        // ── 自訂 AID / APDU 腳本（方向 B）──
        editHceAid = findViewById(R.id.editHceAid);
        editHceApduScript = findViewById(R.id.editHceApduScript);
        btnHceApduSave = findViewById(R.id.btnHceApduSave);
        btnHceApduTemplate = findViewById(R.id.btnHceApduTemplate);
        txtHceApduStatus = findViewById(R.id.txtHceApduStatus);
        editHceApduTest = findViewById(R.id.editHceApduTest);
        btnHceApduTest = findViewById(R.id.btnHceApduTest);
        txtHceApduTestResult = findViewById(R.id.txtHceApduTestResult);
        txtHceApduLastHit = findViewById(R.id.txtHceApduLastHit);
        txtHceApduRuleStats = findViewById(R.id.txtHceApduRuleStats);
        btnHceApduClearHit = findViewById(R.id.btnHceApduClearHit);
        editHceAid.setText(HceSimulationService.getCustomAid(this));
        editHceApduScript.setText(HceSimulationService.getApduScript(this));
        ApduScript parsed = ApduScript.parse(HceSimulationService.getApduScript(this));
        txtHceApduStatus.setText(parsed.size() == 0 ? "尚未儲存 APDU 腳本（預設 AID " + HceApduService.DEFAULT_AID + "）"
                : "已儲存 " + parsed.size() + " 條規則");
        btnHceApduTemplate.setOnClickListener(v -> showTemplatePicker());
        btnHceApduSave.setOnClickListener(v -> saveApduScript());
        btnHceApduTest.setOnClickListener(v -> testApdu());
        btnHceApduClearHit.setOnClickListener(v -> {
            HceSimulationService.clearApduHitStats(this);
            refreshApduHitStatus();
            Toast.makeText(this, "已清除實機 APDU 紀錄", Toast.LENGTH_SHORT).show();
        });
        refreshApduHitStatus();
    }

    /** 方向 AC／AE／AG：顯示實機 APDU 計數、最近 10 筆歷史與熱門規則前 5（onCreate／onResume 更新） */
    private void refreshApduHitStatus() {
        int hitCount = HceSimulationService.getApduHitCount(this);
        int missCount = HceSimulationService.getApduMissCount(this);
        List<ApduHitLog.Entry> history = HceSimulationService.getApduHistory(this);
        if (history == null) history = new ArrayList<>();
        txtHceApduLastHit.setText(ApduHitLog.formatSummary(hitCount, missCount, history, null));
        Map<String,Integer> stats = HceSimulationService.getApduRuleStats(this);
        if (stats == null || stats.isEmpty()) {
            txtHceApduRuleStats.setText("尚無規則命中統計");
        } else {
            txtHceApduRuleStats.setText("熱門規則（前 5）：\n" + ApduRuleStats.formatTop(stats, 5));
        }
    }

    /** 方向 AA：用編輯區目前腳本（不必先儲存）即時測試一筆 APDU，結果顯示在下方文字 */
    private void testApdu() {
        String apduHex = editHceApduTest.getText().toString().trim();
        if (!ApduScript.isValidApduHex(apduHex)) {
            txtHceApduTestResult.setText("APDU 格式錯誤（需為非空、偶數長度的 hex）");
            return;
        }
        ApduScript script = ApduScript.parse(editHceApduScript.getText().toString());
        txtHceApduTestResult.setText(script.explainHex(apduHex));
    }

    /** 方向 AO：載入範本選單（只填入 AID 與腳本編輯區，不自動儲存或註冊） */
    private void showTemplatePicker() {
        final List<ApduTemplates.Template> templates = ApduTemplates.all();
        String[] labels = new String[templates.size()];
        for (int i = 0; i < templates.size(); i++) {
            ApduTemplates.Template t = templates.get(i);
            labels[i] = t.name + " — " + t.note;
        }
        new AlertDialog.Builder(this)
                .setTitle("APDU 範本")
                .setItems(labels, (dialog, which) -> applyTemplate(templates.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    /** 方向 AO：套用範本到編輯區（不儲存、不註冊 AID、不動實機紀錄／統計） */
    private void applyTemplate(ApduTemplates.Template t) {
        if (t == null) return;
        editHceAid.setText(t.aidHex);
        editHceApduScript.setText(t.script);
        txtHceApduStatus.setText("已載入範本「" + t.name + "」（尚未儲存，請確認後按儲存 APDU 腳本）");
        txtHceApduTestResult.setText("");
        Toast.makeText(this, "已載入範本：" + t.name, Toast.LENGTH_SHORT).show();
    }

    /** 儲存 APDU 腳本 + 自訂 AID：先驗證 AID（5–16 bytes hex，可留空），再驗證腳本錯誤行（可選仍要儲存） */
    private void saveApduScript() {
        String aid = editHceAid.getText().toString().replaceAll("[\\s:]", "").toUpperCase(java.util.Locale.US);
        if (!aid.isEmpty()) {
            boolean validAid = aid.matches("[0-9A-F]+") && aid.length() % 2 == 0
                    && aid.length() >= 10 && aid.length() <= 32;
            if (!validAid) {
                Toast.makeText(this, "AID 格式錯誤：需 5–16 bytes 的 hex（10–32 碼，可含空白／冒號）",
                        Toast.LENGTH_SHORT).show();
                return;
            }
        }
        String script = editHceApduScript.getText().toString();
        final List<String> errors = ApduScript.validate(script);
        if (errors.isEmpty()) {
            doSaveApduScript(aid, script);
            return;
        }
        StringBuilder detail = new StringBuilder();
        int shown = Math.min(10, errors.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) detail.append('\n');
            detail.append(errors.get(i));
        }
        if (errors.size() > shown) {
            detail.append("\n…其餘 ").append(errors.size() - shown).append(" 行");
        }
        final String fAid = aid;
        final String fScript = script;
        new AlertDialog.Builder(this)
                .setTitle("APDU 腳本有 " + errors.size() + " 行錯誤")
                .setMessage(detail.toString())
                .setPositiveButton("仍要儲存", (dialog, which) -> doSaveApduScript(fAid, fScript))
                .setNegativeButton("取消", (dialog, which) ->
                        txtHceApduStatus.setText("腳本有 " + errors.size() + " 行錯誤，未儲存"))
                .show();
    }

    /** 實際儲存 AID／腳本、動態註冊 AID、更新狀態列；有錯誤行時加註「（已略過 N 行錯誤）」 */
    private void doSaveApduScript(String aid, String script) {
        ApduScript parsed = ApduScript.parse(script);
        int errorCount = ApduScript.validate(script).size();
        HceSimulationService.setCustomAid(this, aid);
        HceSimulationService.setApduScript(this, script);

        StringBuilder sb = new StringBuilder();
        sb.append("APDU 腳本已儲存：").append(parsed.size()).append(" 條規則");
        if (errorCount > 0) {
            sb.append("（已略過 ").append(errorCount).append(" 行錯誤）");
        }
        if (!aid.isEmpty()) {
            boolean reg = registerAid(aid);
            sb.append(" · AID ").append(aid)
                    .append(reg ? " 已註冊" : "（動態註冊失敗，只能用預設 AID " + HceApduService.DEFAULT_AID + "）");
        } else {
            sb.append(" · 使用預設 AID ").append(HceApduService.DEFAULT_AID);
        }
        txtHceApduStatus.setText(sb.toString());
        Toast.makeText(this, "已儲存 APDU 腳本", Toast.LENGTH_SHORT).show();
    }

    /** 動態註冊自訂 AID（API 21+，category=other） */
    private boolean registerAid(String aidHex) {
        try {
            NfcAdapter adapter = NfcAdapter.getDefaultAdapter(this);
            if (adapter == null) return false;
            android.nfc.cardemulation.CardEmulation ce = android.nfc.cardemulation.CardEmulation.getInstance(adapter);
            android.content.ComponentName cn = new android.content.ComponentName(this, HceApduService.class);
            java.util.List<String> aids = new java.util.ArrayList<>();
            aids.add(aidHex);
            return ce.registerAidsForService(cn, "other", aids);
        } catch (Exception e) {
            return false;
        }
    }

    private void deleteSelectedCard() {
        if (selectedProfile == null) {
            Toast.makeText(this, "請先從清單選取一張卡片", Toast.LENGTH_SHORT).show();
            return;
        }
        int pos = profiles.indexOf(selectedProfile);
        if (pos >= 0) {
            profiles.remove(pos);
            saveProfileList();
            refreshList();
            selectedProfile = null;
            btnDelete.setEnabled(false);
            txtSimStatus.setText("未選擇模擬卡片");
            Toast.makeText(this, "已刪除卡片", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) return;
        try { vibrate(); } catch (Exception ignored) {}

        byte[] uidBytes = tag.getId();
        lastScannedUid = Converter.hex(uidBytes);

        StringBuilder techBuilder = new StringBuilder();
        String[] techList = tag.getTechList();
        if (techList != null) {
            for (String t : techList) {
                String shortName = t.substring(t.lastIndexOf('.') + 1);
                if (techBuilder.length() > 0) techBuilder.append(" ");
                techBuilder.append(shortName);
            }
        }
        lastScannedTech = techBuilder.toString();
        lastScannedAtqa = "";
        lastScannedSak = "";

        NfcA nfcA = NfcA.get(tag);
        if (nfcA != null) {
            try {
                nfcA.connect();
                lastScannedAtqa = Converter.bytesToHex(nfcA.getAtqa());
                lastScannedSak = String.format("%02X", nfcA.getSak() & 0xFF);
                nfcA.close();
            } catch (Exception ignored) {}
        }

        if (lastScannedAtqa.isEmpty()) {
            NfcB nfcB = NfcB.get(tag);
            if (nfcB != null) {
                try {
                    nfcB.connect();
                    byte[] appData = nfcB.getApplicationData();
                    lastScannedAtqa = (appData != null) ? Converter.bytesToHex(appData) : "(NFC-B)";
                    nfcB.close();
                } catch (Exception ignored) {}
            }
        }

        txtScanStatus.setText("UID: " + lastScannedUid + "\n"
                + "技術: " + lastScannedTech + "\n"
                + "ATQA: " + lastScannedAtqa + "\n"
                + "SAK: " + lastScannedSak + "\n\n"
                + "輸入名稱後按「儲存卡片」");
        editCardName.setText("");
        editCardName.setHint("輸入卡片名稱...");
        btnSave.setEnabled(true);
    }

    private void saveCard() {
        if (lastScannedUid.isEmpty()) {
            Toast.makeText(this, "請先掃描卡片", Toast.LENGTH_SHORT).show();
            return;
        }
        String name = editCardName.getText().toString().trim();
        if (name.isEmpty()) {
            name = "卡片_" + lastScannedUid.substring(0, Math.min(8, lastScannedUid.length()));
        }

        HceCardProfile profile = new HceCardProfile(
                UUID.randomUUID().toString().substring(0, 8), name,
                lastScannedUid, lastScannedAtqa, lastScannedSak,
                lastScannedTech, System.currentTimeMillis());

        profiles.add(0, profile);
        while (profiles.size() > MAX_PROFILES) {
            profiles.remove(profiles.size() - 1);
        }
        saveProfileList();
        refreshList();

        txtScanStatus.setText("已儲存: " + name + "\nUID: " + lastScannedUid
                + "\n\n請將 NFC 卡片靠近手機背面以掃描新卡片");
        editCardName.setText("");
        btnSave.setEnabled(false);
        lastScannedUid = "";
    }

    private void startSimulation() {
        if (selectedProfile == null) {
            Toast.makeText(this, "請先從清單選擇一張卡片", Toast.LENGTH_SHORT).show();
            return;
        }

        HceSimulationService.setActiveProfile(this, selectedProfile);

        Intent serviceIntent = new Intent(this, HceSimulationService.class);
        serviceIntent.putExtra("profile_data", true);
        serviceIntent.putExtra("profile_uid", selectedProfile.getUid());
        serviceIntent.putExtra("profile_name", selectedProfile.getName());
        serviceIntent.putExtra("profile_atqa", selectedProfile.getAtqa());
        serviceIntent.putExtra("profile_sak", selectedProfile.getSak());
        serviceIntent.putExtra("profile_tech", selectedProfile.getTechTypes());
        startService(serviceIntent);

        simulationActive = true;
        disableNfcDispatch();

        txtSimStatus.setText("正在模擬: " + selectedProfile.getName()
                + "\nUID: " + selectedProfile.getUid()
                + "\n\n請將另一台裝置靠近本機背面");
        txtSimStatus.setTextColor(0xFF4CAF50);
        btnStartSim.setEnabled(false);
    }

    private void stopSimulation() {
        try {
            stopService(new Intent(this, HceSimulationService.class));
        } catch (Exception ignored) {}

        HceSimulationService.setActiveProfile(this, null);
        simulationActive = false;
        enableNfcDispatch();

        txtSimStatus.setText("模擬已停止");
        txtSimStatus.setTextColor(0xFFFFFFFF);
        btnStartSim.setEnabled(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (txtHceApduLastHit != null) {
            refreshApduHitStatus();
        }
        if (simulationActive) {
            disableNfcDispatch();
        }
    }

    private void loadActiveSimState() {
        HceCardProfile active = HceSimulationService.getActiveProfile(this);
        if (active == null) return;
        for (HceCardProfile p : profiles) {
            if (p.getId().equals(active.getId())) {
                selectedProfile = p;
                simulationActive = true;
                txtSimStatus.setText("正在模擬: " + p.getName()
                        + "\nUID: " + p.getUid()
                        + "\n\n請將另一台裝置靠近本機背面");
                txtSimStatus.setTextColor(0xFF4CAF50);
                btnStartSim.setEnabled(false);
                break;
            }
        }
    }

    private void loadProfiles() {
        profiles.clear();
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int count = prefs.getInt(KEY_COUNT, 0);
        for (int i = 0; i < count; i++) {
            String id = prefs.getString(KEY_PREFIX + i + "_id", "");
            if (id.isEmpty()) continue;
            String name = prefs.getString(KEY_PREFIX + i + "_name", "");
            String uid = prefs.getString(KEY_PREFIX + i + "_uid", "");
            profiles.add(new HceCardProfile(id, name, uid,
                    prefs.getString(KEY_PREFIX + i + "_atqa", ""),
                    prefs.getString(KEY_PREFIX + i + "_sak", ""),
                    prefs.getString(KEY_PREFIX + i + "_tech", ""),
                    prefs.getLong(KEY_PREFIX + i + "_ts", 0)));
        }
    }

    private void saveProfileList() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        int oldCount = prefs.getInt(KEY_COUNT, 0);
        String[] suffixes = {"_id", "_name", "_uid", "_atqa", "_sak", "_tech", "_ts"};
        for (int i = 0; i < oldCount; i++) {
            for (String s : suffixes) editor.remove(KEY_PREFIX + i + s);
        }
        editor.putInt(KEY_COUNT, profiles.size());
        for (int i = 0; i < profiles.size(); i++) {
            HceCardProfile p = profiles.get(i);
            editor.putString(KEY_PREFIX + i + "_id", p.getId());
            editor.putString(KEY_PREFIX + i + "_name", p.getName());
            editor.putString(KEY_PREFIX + i + "_uid", p.getUid());
            editor.putString(KEY_PREFIX + i + "_atqa", p.getAtqa());
            editor.putString(KEY_PREFIX + i + "_sak", p.getSak());
            editor.putString(KEY_PREFIX + i + "_tech", p.getTechTypes());
            editor.putLong(KEY_PREFIX + i + "_ts", p.getTimestamp());
        }
        editor.commit();
    }

    private void refreshList() {
        listDisplay.clear();
        for (HceCardProfile p : profiles) {
            listDisplay.add(p.getName() + "  |  " + p.getUid());
        }
        listAdapter.notifyDataSetChanged();
    }
}
