/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.3.1
 */
package com.helirfid;

import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * 工具箱第二層：列出某個分類底下的工具按鈕（由 ToolCatalog 產生）。
 * 按鈕標籤與目標 Activity 與舊版 ToolsActivity 完全相同，只是搬到分類裡。
 */
public class ToolsCategoryActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY = "category_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tools_category);

        TextView txtTitle = findViewById(R.id.txtCategoryTitle);
        TextView txtDesc = findViewById(R.id.txtCategoryDesc);
        LinearLayout list = findViewById(R.id.categoryList);

        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_CATEGORY);
        ToolCatalog.Category cat = ToolCatalog.findById(id);
        if (cat == null) {
            txtTitle.setText("分類不存在");
            txtDesc.setText("請從工具箱重新進入。");
            return;
        }

        if (getSupportActionBar() != null) getSupportActionBar().setTitle("工具箱 · " + cat.name);
        txtTitle.setText(cat.name + "（" + cat.entries.size() + "）");
        txtDesc.setText(cat.desc);

        for (ToolCatalog.Entry e : cat.entries) {
            MaterialButton btn = new MaterialButton(this);
            btn.setText(e.label);
            btn.setAllCaps(false);
            btn.setCornerRadius(dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> openTool(e.activityClass));
            list.addView(btn);
        }
    }

    private void openTool(String activityClass) {
        try {
            Class<?> cls = Class.forName("com.helirfid." + activityClass);
            startActivity(new Intent(this, cls));
        } catch (Exception e) {
            Toast.makeText(this, "啟動失敗：" + activityClass, Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
