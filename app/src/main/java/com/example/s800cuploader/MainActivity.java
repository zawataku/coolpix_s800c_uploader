package com.example.s800cuploader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {

    private static final int REQUEST_PICK_IMAGE = 1;

    private EditText editEndpoint;
    private TextView textStatus;
    private Button btnUpload;

    private Uri selectedImageUri = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        editEndpoint = (EditText) findViewById(R.id.edit_endpoint);
        textStatus = (TextView) findViewById(R.id.text_status);
        Button btnSelectPhoto = (Button) findViewById(R.id.btn_select_photo);
        btnUpload = (Button) findViewById(R.id.btn_upload);

        // 写真選択ボタンの処理
        btnSelectPhoto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("image/*");
                startActivityForResult(intent, REQUEST_PICK_IMAGE);
            }
        });

        // アップロードボタンの処理
        btnUpload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = editEndpoint.getText().toString().trim();
                if (url.isEmpty()) {
                    Toast.makeText(MainActivity.this, "URLを入力してください", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (selectedImageUri != null) {
                    new UploadTask().execute(url, selectedImageUri.toString());
                }
            }
        });
    }

    // 写真選択後のコールバック
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            selectedImageUri = data.getData();
            textStatus.setText("選択済み: " + selectedImageUri.toString());
            btnUpload.setEnabled(true);
        }
    }

    // 非同期アップロード処理 (Android 2.3向け)
    private class UploadTask extends AsyncTask<String, Void, String> {

        @Override
        protected void onPreExecute() {
            textStatus.setText("アップロード中...");
            btnUpload.setEnabled(false);
        }

        @Override
        protected String doInBackground(String... params) {
            String uploadUrl = params[0];
            Uri fileUri = Uri.parse(params[1]);
            String boundary = "*****" + System.currentTimeMillis() + "*****";
            String lineEnd = "\r\n";
            String twoHyphens = "--";

            HttpURLConnection conn = null;
            DataOutputStream dos = null;
            InputStream fileInputStream = null;

            try {
                URL url = new URL(uploadUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setDoInput(true);
                conn.setDoOutput(true);
                conn.setUseCaches(false);
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Connection", "Keep-Alive");
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                dos = new DataOutputStream(conn.getOutputStream());

                // Multipart Header
                dos.writeBytes(twoHyphens + boundary + lineEnd);
                // サーバー側で受け取るパラメータ名を "file"、ファイル名を "photo.jpg" としています
                dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"photo.jpg\"" + lineEnd);
                dos.writeBytes("Content-Type: image/jpeg" + lineEnd);
                dos.writeBytes(lineEnd);

                // URIから直接ストリームを開いて書き込み
                fileInputStream = getContentResolver().openInputStream(fileUri);
                int bytesAvailable = fileInputStream.available();
                int maxBufferSize = 1024 * 1024; // 1MB buffer
                int bufferSize = Math.min(bytesAvailable, maxBufferSize);
                byte[] buffer = new byte[bufferSize];

                int bytesRead = fileInputStream.read(buffer, 0, bufferSize);
                while (bytesRead > 0) {
                    dos.write(buffer, 0, bufferSize);
                    bytesAvailable = fileInputStream.available();
                    bufferSize = Math.min(bytesAvailable, maxBufferSize);
                    bytesRead = fileInputStream.read(buffer, 0, bufferSize);
                }

                dos.writeBytes(lineEnd);
                dos.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);

                // レスポンスコードの取得
                int serverResponseCode = conn.getResponseCode();

                if (serverResponseCode == 200 || serverResponseCode == 201) {
                    return "成功: " + serverResponseCode;
                } else {
                    return "エラー: HTTP " + serverResponseCode;
                }

            } catch (Exception e) {
                e.printStackTrace();
                return "例外発生: " + e.getMessage();
            } finally {
                try {
                    if (fileInputStream != null) fileInputStream.close();
                    if (dos != null) { dos.flush(); dos.close(); }
                    if (conn != null) conn.disconnect();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        @Override
        protected void onPostExecute(String result) {
            textStatus.setText("結果: " + result);
            btnUpload.setEnabled(true);
            Toast.makeText(MainActivity.this, result, Toast.LENGTH_LONG).show();
        }
    }
}