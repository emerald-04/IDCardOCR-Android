package com.example.idcardocr;

import android.util.Base64;
import android.util.Log;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;



public class OcrUtils {

    private static final String SECRET_ID = DotEnvReader.getSecretId();
    private static final String SECRET_KEY = DotEnvReader.getSecretKey();
    private static final String REGION = DotEnvReader.getRegion();

    // 腾讯云OCR服务配置
    private static final String SERVICE = "ocr";
    private static final String HOST = "ocr.tencentcloudapi.com";

    private static final String ACTION = "IDCardOCR";
    private static final String VERSION = "2018-11-19";

    // 日志标签
    private static final String TAG = "OCRUtils";

    /**
     * 将字节数组转换为十六进制字符串
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    /**
     * 计算HMAC-SHA256签名
     */
    private static byte[] hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(key, "HmacSHA256");
        mac.init(secretKeySpec);
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 计算SHA256哈希值
     */
    private static String sha256Hex(String data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hash);
        } catch (Exception e) {
            Log.e(TAG, "SHA256计算失败", e);
            return "";
        }
    }

    /**
     * 计算V3签名
     */
    private static String signV3(String secretKey, String date, String service,
                                 String stringToSign) throws Exception {
        // 第1步：计算派生密钥
        byte[] secretDate = hmacSha256(("TC3" + secretKey).getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmacSha256(secretDate, service);
        byte[] secretSigning = hmacSha256(secretService, "tc3_request");

        // 第2步：计算最终签名
        byte[] signature = hmacSha256(secretSigning, stringToSign);
        return bytesToHex(signature);
    }

    /**
     * 将图片文件转换为Base64字符串
     */
    public static String imageToBase64(String imagePath) {
        try {
            java.io.File file = new java.io.File(imagePath);

            // 检查文件是否存在
            if (!file.exists()) {
                Log.e(TAG, "图片文件不存在: " + imagePath);
                return "";
            }

            // 检查文件大小（腾讯云限制4MB）
            long fileSize = file.length();
            if (fileSize > 4 * 1024 * 1024) {
                Log.e(TAG, "图片太大: " + fileSize + "字节");
                return "";
            }

            byte[] bytes = new byte[(int) file.length()];
            java.io.FileInputStream fis = new java.io.FileInputStream(file);
            int bytesRead = fis.read(bytes);
            fis.close();

            if (bytesRead != file.length()) {
                Log.e(TAG, "图片读取不完整");
                return "";
            }

            // 转换为Base64并移除换行符
            String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
            Log.d(TAG, "Base64长度: " + base64.length());
            return base64;

        } catch (Exception e) {
            Log.e(TAG, "图片转Base64失败", e);
            return "";
        }
    }

    /**
     * 调用腾讯云OCR识别身份证
     */
    public static String recognizeIdCard(String imageBase64) {

        if (SECRET_ID == null || SECRET_KEY == null) {
            return "{\"Error\":{\"Code\":\"CONFIG_ERROR\",\"Message\":\"请配置.env文件\"}}";
        }
        Log.d(TAG, "开始调用OCR识别...");

        // 检查Base64数据
        if (imageBase64 == null || imageBase64.isEmpty()) {
            return "{\"Error\":{\"Code\":\"INVALID_IMAGE\",\"Message\":\"图片数据为空\"}}";
        }

        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://" + HOST);
            conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setUseCaches(false);

            // 3. 构建请求体
            String payload = String.format(
                    "{\"ImageBase64\":\"%s\",\"CardSide\":\"FRONT\"}",
                    imageBase64
            );

            Log.d(TAG, "请求体长度: " + payload.length());

            // 4. 获取时间戳
            long timestamp = System.currentTimeMillis() / 1000;

            // 5. 计算日期（UTC时间）
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            String date = sdf.format(new Date(timestamp * 1000));

            Log.d(TAG, "时间戳: " + timestamp + ", 日期: " + date);

            // 6. 构建规范请求串
            String canonicalHeaders = "content-type:application/json; charset=utf-8\n" +
                    "host:" + HOST + "\n";

            String signedHeaders = "content-type;host";

            String hashedPayload = sha256Hex(payload);

            String canonicalRequest = "POST\n" +
                    "/\n" +
                    "\n" +
                    canonicalHeaders + "\n" +
                    signedHeaders + "\n" +
                    hashedPayload;

            Log.d(TAG, "规范请求串: " + canonicalRequest.substring(0, Math.min(100, canonicalRequest.length())) + "...");

            // 7. 计算规范请求串的哈希
            String hashedCanonicalRequest = sha256Hex(canonicalRequest);

            // 8. 构建凭证范围
            String credentialScope = date + "/" + SERVICE + "/tc3_request";

            // 9. 构建待签名字符串
            String stringToSign = "TC3-HMAC-SHA256\n" +
                    timestamp + "\n" +
                    credentialScope + "\n" +
                    hashedCanonicalRequest;

            Log.d(TAG, "待签名字符串: " + stringToSign.substring(0, Math.min(100, stringToSign.length())) + "...");

            // 10. 计算签名
            String signature = signV3(SECRET_KEY, date, SERVICE, stringToSign);

            Log.d(TAG, "计算出的签名: " + signature);

            // 11. 构建Authorization头
            String authorization = "TC3-HMAC-SHA256 " +
                    "Credential=" + SECRET_ID + "/" + credentialScope + ", " +
                    "SignedHeaders=" + signedHeaders + ", " +
                    "Signature=" + signature;

            Log.d(TAG, "Authorization: " + authorization);

            // 12. 设置请求头
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Host", HOST);
            conn.setRequestProperty("X-TC-Action", ACTION);
            conn.setRequestProperty("X-TC-Version", VERSION);
            conn.setRequestProperty("X-TC-Timestamp", String.valueOf(timestamp));
            conn.setRequestProperty("X-TC-Region", REGION);
            conn.setRequestProperty("Authorization", authorization);

            // 13. 发送请求数据
            OutputStream os = conn.getOutputStream();
            os.write(payload.getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            // 14. 获取响应
            int responseCode = conn.getResponseCode();
            Log.d(TAG, "响应码: " + responseCode);

            InputStream is;
            if (responseCode == HttpURLConnection.HTTP_OK) {
                is = conn.getInputStream();
            } else {
                is = conn.getErrorStream();
                if (is == null) {
                    return "{\"Error\":{\"Code\":\"HTTP_" + responseCode + "\",\"Message\":\"请求失败，无错误信息\"}}";
                }
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
            br.close();

            String result = response.toString();
            Log.d(TAG, "响应内容: " + result);

            return result;

        } catch (Exception e) {
            Log.e(TAG, "OCR识别失败", e);
            return "{\"Error\":{\"Code\":\"EXCEPTION\",\"Message\":\"" +
                    e.getClass().getSimpleName() + ": " + e.getMessage() + "\"}}";
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}