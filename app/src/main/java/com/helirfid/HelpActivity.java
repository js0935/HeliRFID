package com.helirfid;

import android.os.Bundle;
import android.widget.TextView;

public class HelpActivity extends BaseNfcActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        String version = BuildConfig.VERSION_NAME;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("HeliRFID v" + version + " 使用說明");
        }
        TextView txtTitle = findViewById(R.id.txtHelpTitle);
        if (txtTitle != null) txtTitle.setText("HeliRFID v" + version + " 使用說明");
        TextView txtFooter = findViewById(R.id.txtHelpFooter);
        if (txtFooter != null) txtFooter.setText("HeliRFID v" + version + " | 禾秝軟體開發團隊");
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
