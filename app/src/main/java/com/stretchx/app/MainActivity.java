package com.stretchx.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private TextView txtStatus;
    private Button btnShizuku;
    private Button btnAuto;
    private Button btnAlways;
    private Button btnRestore;

    private static final int REQUEST_CODE = 1001;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
        new Shizuku.OnRequestPermissionResultListener() {
            @Override
            public void onRequestPermissionResult(int requestCode, int grantResult) {
                if (requestCode == REQUEST_CODE) {
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        txtStatus.setText("Shizuku: Izin diberikan");
                    } else {
                        txtStatus.setText("Shizuku: Izin ditolak");
                    }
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
                txtStatus.setText("Shizuku: Izin sudah diberikan");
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
            txtStatus.setText("Status: Tampilan normal")
        );
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        super.onDestroy();
    }
}
