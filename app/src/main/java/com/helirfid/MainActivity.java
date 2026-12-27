package com.helirfid;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

/** HeliRFID v5 — 只做三件事：讀卡號 / 金鑰 / 卡片模擬 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btnTabUid).setOnClickListener(v -> show(new UidFragment()));
        findViewById(R.id.btnTabKey).setOnClickListener(v -> show(new KeyFragment()));
        findViewById(R.id.btnTabSim).setOnClickListener(v -> show(new SimFragment()));

        if (savedInstanceState == null) show(new UidFragment());
    }

    private void show(Fragment f) {
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
    }
}
