package com.example.idcardocr;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;

public class ResultActivity extends AppCompatActivity {

    // 定义各个文本框
    private TextView tvName, tvGender, tvNation, tvBirth,
            tvAddress, tvIdNumber, tvAuthority, tvValidDate;
    private Button btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        // 初始化所有视图
        initViews();

        // 设置返回按钮点击事件
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();  // 关闭当前页面，返回上一页
            }
        });

        // 显示识别结果
        showResult();
    }

    private void initViews() {
        // 找到布局文件中的所有文本框和按钮
        tvName = findViewById(R.id.tvName);
        tvGender = findViewById(R.id.tvGender);
        tvNation = findViewById(R.id.tvNation);
        tvBirth = findViewById(R.id.tvBirth);
        tvAddress = findViewById(R.id.tvAddress);
        tvIdNumber = findViewById(R.id.tvIdNumber);
        tvAuthority = findViewById(R.id.tvAuthority);
        tvValidDate = findViewById(R.id.tvValidDate);
        btnBack = findViewById(R.id.btnBack);
    }

    private void showResult() {
        // 从Intent中获取识别结果
        String resultJson = getIntent().getStringExtra("OCR_RESULT");

        if (resultJson == null || resultJson.isEmpty()) {
            tvName.setText("没有收到识别结果");
            return;
        }

        Log.d("ResultActivity", "原始JSON: " + resultJson);

        try {
            // 解析JSON数据
            org.json.JSONObject json = new org.json.JSONObject(resultJson);

            // 检查是否有错误
            if (json.has("Error")) {
                org.json.JSONObject error = json.getJSONObject("Error");
                String errorMsg = "错误代码: " + error.optString("Code", "未知") +
                        "\n错误信息: " + error.optString("Message", "未知");
                tvName.setText(errorMsg);
                return;
            }

            // 获取Response部分
            org.json.JSONObject response = json.optJSONObject("Response");
            if (response == null) {
                tvName.setText("响应格式错误：没有Response字段");
                return;
            }

            // 显示识别结果到对应的文本框
            // 注意：字段名来自腾讯云API文档，可能区分大小写

            // 姓名
            // 尝试不同的字段名
            if (response.has("Name")) {
                String name = response.optString("Name",
                        response.optString("name",
                                response.optString("姓名", "未识别")));
                tvName.setText(name);
            }
            // 性别
            if (response.has("Sex")) {
                tvGender.setText(response.optString("Sex", "未识别"));
            } else {
                tvGender.setText("未识别");
            }

            // 民族
            if (response.has("Nation")) {
                tvNation.setText(response.optString("Nation", "未识别"));
            } else {
                tvNation.setText("未识别");
            }

            // 出生日期
            if (response.has("Birth")) {
                String birth = response.optString("Birth", "未识别");
                // 格式化日期（如果API返回的是yyyyMMdd格式）
                if (birth.length() == 8 && birth.matches("\\d{8}")) {
                    birth = birth.substring(0,4) + "-" + birth.substring(4,6) + "-" + birth.substring(6,8);
                }
                tvBirth.setText(birth);
            } else {
                tvBirth.setText("未识别");
            }

            // 住址
            if (response.has("Address")) {
                tvAddress.setText(response.optString("Address", "未识别"));
            } else {
                tvAddress.setText("未识别");
            }

            // 身份证号码
            if (response.has("IdNum")) {
                String idNum = response.optString("IdNum", "未识别");
                // 格式化显示（每4位加空格）
                if (idNum.length() == 18) {
                    idNum = idNum.substring(0,6) + " " +
                            idNum.substring(6,14) + " " +
                            idNum.substring(14);
                }
                tvIdNumber.setText(idNum);
            } else {
                tvIdNumber.setText("未识别");
            }

            // 签发机关（可能在AdvancedInfo中）
            if (response.has("AdvancedInfo")) {
                org.json.JSONObject advancedInfo = response.getJSONObject("AdvancedInfo");
                if (advancedInfo.has("Authority")) {
                    tvAuthority.setText(advancedInfo.optString("Authority", "未识别"));
                } else {
                    tvAuthority.setText("未识别");
                }

                if (advancedInfo.has("ValidDate")) {
                    tvValidDate.setText(advancedInfo.optString("ValidDate", "未识别"));
                } else {
                    tvValidDate.setText("未识别");
                }
            } else {
                // 如果没有AdvancedInfo，尝试从其他字段获取
                if (response.has("Authority")) {
                    tvAuthority.setText(response.optString("Authority", "未识别"));
                } else {
                    tvAuthority.setText("未识别");
                }

                if (response.has("ValidDate")) {
                    tvValidDate.setText(response.optString("ValidDate", "未识别"));
                } else {
                    tvValidDate.setText("未识别");
                }
            }

            // 如果有警告信息，可以显示在某个字段
            if (response.has("WarnInfos")) {
                org.json.JSONArray warnInfos = response.getJSONArray("WarnInfos");
                if (warnInfos.length() > 0) {
                    String warnMsg = "注意：";
                    for (int i = 0; i < warnInfos.length(); i++) {
                        warnMsg += warnInfos.getInt(i) + " ";
                    }
                    // 可以在界面上添加一个TextView来显示警告
                }
            }

        } catch (Exception e) {
            Log.e("ResultActivity", "JSON解析失败", e);

            // 显示原始数据的前100个字符用于调试
            String debugInfo = resultJson.length() > 100 ?
                    resultJson.substring(0, 100) + "..." : resultJson;
            tvName.setText("解析失败：" + e.getMessage() + "\n原始数据：" + debugInfo);
        }
    }
}