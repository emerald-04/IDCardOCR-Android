package com.example.idcardocr;

import android.content.Context;
import android.util.Log;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

public class DotEnvReader {
    private static final String TAG = "DotEnvReader";
    private static String secretId = "";
    private static String secretKey = "";
    private static String region = "";

    // 初始化方法（只需调用一次）
    public static void init(Context context) {
        try {
            // 从assets文件夹读取.env文件
            InputStream is = context.getAssets().open("ocr.env");
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));

            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                // 跳过注释和空行
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                // 查找并解析我们的三个变量
                if (line.startsWith("SECRET_ID=")) {
                    secretId = line.substring("SECRET_ID=".length()).trim();
                    // 去除可能的引号
                    if (secretId.startsWith("\"") && secretId.endsWith("\"")) {
                        secretId = secretId.substring(1, secretId.length() - 1);
                    }
                    Log.d(TAG, "已读取SecretId: " + secretId.substring(0, Math.min(3, secretId.length())) + "...");

                } else if (line.startsWith("SECRET_KEY=")) {
                    secretKey = line.substring("SECRET_KEY=".length()).trim();
                    if (secretKey.startsWith("\"") && secretKey.endsWith("\"")) {
                        secretKey = secretKey.substring(1, secretKey.length() - 1);
                    }
                    Log.d(TAG, "已读取SecretKey: " + secretKey.substring(0, Math.min(3, secretKey.length())) + "...");

                } else if (line.startsWith("REGION=")) {
                    region = line.substring("REGION=".length()).trim();
                    if (region.startsWith("\"") && region.endsWith("\"")) {
                        region = region.substring(1, region.length() - 1);
                    }
                    Log.d(TAG, "已读取Region: " + region);
                }
            }

            reader.close();
            is.close();

            // 检查是否读取成功
            if (secretId.isEmpty() || secretKey.isEmpty()) {
                Log.e(TAG, "警告：未能从.env文件中读取到密钥！");
            } else {
                Log.d(TAG, "✅ .env文件读取成功");
            }

        } catch (Exception e) {
            Log.e(TAG, "❌ 读取.env文件失败: " + e.getMessage());
        }
    }

    // 获取密钥的方法
    public static String getSecretId() {
        return secretId;
    }

    public static String getSecretKey() {
        return secretKey;
    }

    public static String getRegion() {
        return region;
    }
}