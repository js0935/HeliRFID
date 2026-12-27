package com.helirfid;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/** 模組 3：卡片模擬（HCE NDEF Type 4） */
public class SimFragment extends Fragment {

    private RadioGroup rg;
    private EditText edit;
    private TextView txtStatus;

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

        int type = HceNdefService.getType(requireContext());
        String data = HceNdefService.getData(requireContext());
        if (type != HceNdefService.TYPE_NONE) {
            edit.setText(data);
            switch (type) {
                case HceNdefService.TYPE_URL: rg.check(R.id.rbSimUrl); break;
                case HceNdefService.TYPE_PHONE: rg.check(R.id.rbSimPhone); break;
                case HceNdefService.TYPE_SMS: rg.check(R.id.rbSimSms); break;
                default: rg.check(R.id.rbSimText); break;
            }
            txtStatus.setText("目前模擬：" + typeName(type) + " — " + data);
        } else {
            txtStatus.setText("目前沒有模擬內容");
        }

        v.findViewById(R.id.btnSimApply).setOnClickListener(x -> {
            int t = currentType();
            String d = edit.getText().toString().trim();
            if (d.isEmpty()) {
                Toast.makeText(requireContext(), "請輸入內容", Toast.LENGTH_SHORT).show();
                return;
            }
            HceNdefService.apply(requireContext(), t, d);
            txtStatus.setText("已套用：" + typeName(t) + " — " + d + "\n（把另一支手機/讀卡機靠近手機背面即可讀到 NDEF）");
        });

        v.findViewById(R.id.btnSimClear).setOnClickListener(x -> {
            HceNdefService.clear(requireContext());
            txtStatus.setText("已清除模擬");
        });
    }

    private int currentType() {
        int id = rg.getCheckedRadioButtonId();
        if (id == R.id.rbSimUrl) return HceNdefService.TYPE_URL;
        if (id == R.id.rbSimPhone) return HceNdefService.TYPE_PHONE;
        if (id == R.id.rbSimSms) return HceNdefService.TYPE_SMS;
        return HceNdefService.TYPE_TEXT;
    }

    private static String typeName(int t) {
        switch (t) {
            case HceNdefService.TYPE_URL: return "網址";
            case HceNdefService.TYPE_PHONE: return "電話";
            case HceNdefService.TYPE_SMS: return "簡訊";
            case HceNdefService.TYPE_TEXT: return "文字";
            default: return "無";
        }
    }
}
