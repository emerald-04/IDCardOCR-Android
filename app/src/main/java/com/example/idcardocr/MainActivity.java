package com.example.idcardocr;

import android.content.Intent;
import android.util.Log;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.annotation.NonNull;

public class MainActivity extends AppCompatActivity {

    // 定义一些变量，后面会用到
    private static final int PICK_IMAGE_REQUEST = 1;  // 选图片的请求代码
    private Button btnSelectImage, btnRecognize;
    private ImageView imageView;
    private TextView tvPreview;
    private String currentImagePath;  // 存储图片路径
    private static final String TAG = "MainActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DotEnvReader.init(getApplicationContext());
        setContentView(R.layout.activity_main);

        // 请求存储权限
        requestStoragePermission();

        findViews();
        setupClickListeners();
    }

    // 请求存储权限的方法
    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13及以上
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        100);
            }
        } else {
            // Android 12及以下
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        100);
            }
        }
    }

    // 处理权限请求结果
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "权限已授予", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "需要存储权限来选择图片", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void findViews() {
        btnSelectImage = findViewById(R.id.btnSelectImage);  // 找"选择图片"按钮
        btnRecognize = findViewById(R.id.btnRecognize);      // 找"识别"按钮
        imageView = findViewById(R.id.imageView);            // 找图片显示框
        tvPreview = findViewById(R.id.tvPreview);            // 找结果显示文字框
    }

    private void setupClickListeners() {
        // 点击"选择图片"按钮时做什么
        btnSelectImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectImage();
            }
        });

        // 点击"识别"按钮时做什么
        btnRecognize.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                recognizeIdCard();
            }
        });
    }

    // 打开手机相册选图片
    private void selectImage() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");  // 设置只能选择图片文件
        startActivityForResult(intent, PICK_IMAGE_REQUEST);
    }

    // 处理选完图片后的结果
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        // 检查是不是我们发起的选图片请求，并且用户确实选了图片
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();  // 获取选中图片的地址

            try {
                // 把选中的图片复制到应用的临时文件夹
                InputStream is = getContentResolver().openInputStream(uri);
                File cacheDir = getCacheDir();  // 获取应用的缓存目录
                File cacheFile = new File(cacheDir, "temp_id_card.jpg");

                FileOutputStream fos = new FileOutputStream(cacheFile);

                byte[] buffer = new byte[1024];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                }

                fos.close();
                is.close();

                // 保存图片路径，显示图片，启用识别按钮
                currentImagePath = cacheFile.getAbsolutePath();
                imageView.setImageURI(uri);
                btnRecognize.setEnabled(true);  // 让识别按钮可以点击
                tvPreview.setText("图片已选择，点击下方按钮开始识别");

            } catch (Exception e) {
                Toast.makeText(this, "图片读取失败", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // 开始识别身份证
    private void recognizeIdCard() {
        if (currentImagePath == null) {
            Toast.makeText(this, "请先选择图片", Toast.LENGTH_SHORT).show();
            return;
        }

        // 显示"正在识别"
        tvPreview.setText("正在识别中...\n请耐心等待");
        btnRecognize.setEnabled(false);
        btnSelectImage.setEnabled(false);  // 防止选择新图片

        // 在新线程中执行网络请求
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // 1. 显示进度
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvPreview.setText("正在转换图片格式...");
                        }
                    });

                    // 2. 将图片转换为Base64
                    String imageBase64 = OcrUtils.imageToBase64(currentImagePath);

                    if (imageBase64.isEmpty()) {
                        throw new Exception("图片转换失败，请选择清晰的身份证正面照片");
                    }

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvPreview.setText("正在调用腾讯云OCR服务...");
                        }
                    });

                    // 3. 调用OCR识别
                    final String result = OcrUtils.recognizeIdCard(imageBase64);

                    // 4. 回到主线程显示结果
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            // 解析结果
                            try {
                                if (result.contains("Error") || result.contains("error")) {
                                    // 显示错误信息
                                    String errorMsg = "识别失败";
                                    if (result.contains("Message")) {
                                        // 尝试提取错误信息
                                        int start = result.indexOf("\"Message\":\"") + 11;
                                        int end = result.indexOf("\"", start);
                                        if (start > 10 && end > start) {
                                            errorMsg = result.substring(start, end);
                                        }
                                    }

                                    if (result.contains("Signature")) {
                                        errorMsg = "签名错误，请检查密钥配置";
                                    } else if (result.contains("expired") || result.contains("Expire")) {
                                        errorMsg = "签名过期，请检查系统时间";
                                    } else if (result.contains("AuthFailure")) {
                                        errorMsg = "认证失败，请检查密钥";
                                    }

                                    tvPreview.setText("识别失败：\n" + errorMsg);
                                    Toast.makeText(MainActivity.this, errorMsg, Toast.LENGTH_LONG).show();

                                } else if (result.contains("Response")) {
                                    tvPreview.setText("识别成功！正在跳转...");

                                    // 延迟一会儿跳转，让用户看到成功提示
                                    new android.os.Handler().postDelayed(new Runnable() {
                                        @Override
                                        public void run() {
                                            // 跳转到结果页面
                                            Intent intent = new Intent(MainActivity.this, ResultActivity.class);
                                            intent.putExtra("OCR_RESULT", result);
                                            startActivity(intent);
                                        }
                                    }, 1000);

                                } else {
                                    tvPreview.setText("未知响应格式：\n" + result.substring(0, Math.min(100, result.length())));
                                }

                            } catch (Exception e) {
                                tvPreview.setText("结果解析失败：\n" + e.getMessage());
                            }

                            // 重新启用按钮
                            btnRecognize.setEnabled(true);
                            btnSelectImage.setEnabled(true);
                        }
                    });

                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvPreview.setText("识别失败：\n" + e.getMessage());
                            Toast.makeText(MainActivity.this, "识别失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                            btnRecognize.setEnabled(true);
                            btnSelectImage.setEnabled(true);
                        }
                    });
                }
            }
        }).start();
    }
}