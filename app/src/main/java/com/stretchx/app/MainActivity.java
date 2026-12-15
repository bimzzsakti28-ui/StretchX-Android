package com.stretchx.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView txtStatus;
    private Button btnAuto;
    private Button btnAlways;
    private Button btnRestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);

        txtStatus = findViewById(R.id.txtStatus);
        btnAuto = findViewById(R.id.btnAuto);
        btnAlways = findViewById(R.id.btnAlways);
        btnRestore = findViewById(R.id.btnRestore);

        btnAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                txtStatus.setText("Auto Stretch: Belum dikonfigurasi");
            }
        });

        btnAlways.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                txtStatus.setText("Always Stretch: Belum dikonfigurasi");
            }
        });

        btnRestore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                txtStatus.setText("Status: Tampilan normal");
            }
        });
    }
}
