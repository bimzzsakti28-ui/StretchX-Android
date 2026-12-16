
package com.stretchx.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.pm.PackageManager;
import android.widget.Button;
import android.widget.TextView;

import rikka.shizuku.Shizuku;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private TextView txtStatus;
    private Button btnShizuku;
    private Button btnAuto;
    private Button btnAlways;
    private Button btnRestore;

    private static final int REQUEST_CODE = 1001;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
        (requestCode, grantResult) -> {
            if (requestCode == REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    checkDisplayInfo();
                } else {
                    txtStatus.setText("Shizuku: Izin ditolak");
                }
            }
        };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);

        txtStatus = findViewById(R.id.txtStatus);
        btnShizuku = findViewById(R.id.btnShizuku);
        btnAuto = findViewById(R.id.btnAuto);
        btnAlways = findViewById(R.id.btnAlways);
        btnRestore = findViewById(R.id.btnRestore);

        Shizuku.addRequestPermissionResultListener(permissionListener);

        btnShizuku.setOnClickListener(v -> {
            if (!Shizuku.pingBinder()) {
                txtStatus.setText("Shizuku belum aktif");
                return;
            }

            if (Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED) {
                checkDisplayInfo();
            } else {
                Shizuku.requestPermission(REQUEST_CODE);
            }
        });

        btnAuto.setOnClickListener(v ->
            txtStatus.setText("Auto Stretch: Belum dikonfigurasi")
        );

        btnAlways.setOnClickListener(v ->
            txtStatus.setText("Always Stretch: Belum dikonfigurasi")
        );

        btnRestore.setOnClickListener(v ->
            txtStatus.setText("Status: Belum ada perubahan layar")
        );
    }

    private void checkDisplayInfo() {
        txtStatus.setText("Memeriksa layar...");

        new Thread(() -> {
            String result;

            try {
                Process process = Shizuku.newProcess(
                    new String[]{"sh", "-c", "wm size; wm density 2>&1"},
                    null,
                    null
                );

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream())
                );

                StringBuilder output = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }

                int exitCode = process.waitFor();

                result = exitCode == 0
                    ? "Informasi layar:\n" + output
                    : "Pemeriksaan gagal:\n" + output;

                reader.close();
                process.destroy();

            } catch (Exception e) {
                result = "Error: " + e.getMessage();
            }

            final String finalResult = result;

            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        super.onDestroy();
    }
}
