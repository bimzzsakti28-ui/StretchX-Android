
package com.stretchx.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Handler;
import android.os.Looper;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.widget.Button;
import android.widget.TextView;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private TextView txtStatus;
    private IBinder displayBinder;

    private boolean serviceBound = false;

    private static final int REQUEST_CODE = 1001;
    private static final String DESCRIPTOR =
            "com.stretchx.app.IDisplayService";

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
            (requestCode, grantResult) -> {
                if (requestCode == REQUEST_CODE) {
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        connectDisplayService();
                    } else {
                        txtStatus.setText("Shizuku: Izin ditolak");
                    }
                }
            };

    private final ServiceConnection serviceConnection =
            new ServiceConnection() {
        @Override
        public void onServiceConnected(
                ComponentName name, IBinder service) {
            displayBinder = service;
            checkDisplayInfo();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            displayBinder = null;
            serviceBound = false;
            txtStatus.setText("Display Service terputus");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);

        txtStatus = findViewById(R.id.txtStatus);

        Button btnShizuku = findViewById(R.id.btnShizuku);
        Button btnAuto = findViewById(R.id.btnAuto);
        Button btnAlways = findViewById(R.id.btnAlways);
        Button btnRestore = findViewById(R.id.btnRestore);

        Shizuku.addRequestPermissionResultListener(permissionListener);

        btnShizuku.setOnClickListener(v -> {
            if (!Shizuku.pingBinder()) {
                txtStatus.setText("Shizuku belum aktif");
                return;
            }

            if (Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED) {
                connectDisplayService();
            } else {
                Shizuku.requestPermission(REQUEST_CODE);
            }
        });

        btnAuto.setOnClickListener(v ->
                txtStatus.setText("Auto Stretch: Belum dikonfigurasi"));

        btnAlways.setOnClickListener(v ->
                txtStatus.setText("Always Stretch: Belum dikonfigurasi"));

        btnRestore.setOnClickListener(v ->
                txtStatus.setText("Status: Belum ada perubahan layar"));
    }

    private void connectDisplayService() {
        if (serviceBound) {
            checkDisplayInfo();
            return;
        }

        txtStatus.setText("Menghubungkan Display Service...");

        ComponentName component = new ComponentName(
                getPackageName(),
                DisplayService.class.getName()
        );

        Shizuku.UserServiceArgs args =
                new Shizuku.UserServiceArgs(component)
                        .daemon(false)
                        .processNameSuffix("display")
                        .tag("StretchXDisplay");

        try {
            serviceBound = true;
            Shizuku.bindUserService(args, serviceConnection);
        } catch (Exception e) {
            serviceBound = false;
            txtStatus.setText("Gagal menghubungkan: " + e.getMessage());
        }
    }

    private void checkDisplayInfo() {
        txtStatus.setText("Memeriksa informasi layar...");

        new Thread(() -> {
            String result;

            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();

            try {
                IBinder binder = displayBinder;

                if (binder == null) {
                    throw new Exception("Binder belum tersedia");
                }

                data.writeInterfaceToken(DESCRIPTOR);

                boolean sent = binder.transact(1, data, reply, 0);

                if (!sent) {
                    throw new Exception("Transaksi Binder gagal");
                }

                reply.readException();
                result = "Informasi layar:\n" + reply.readString();

            } catch (Exception e) {
                result = "Error: " + e.getMessage();
            } finally {
                data.recycle();
                reply.recycle();
            }

            String finalResult = result;
            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);

        if (serviceBound) {
            Shizuku.unbindUserService(
                    new Shizuku.UserServiceArgs(
                            new ComponentName(
                                    getPackageName(),
                                    DisplayService.class.getName()
                            )
                    ).daemon(false)
                     .processNameSuffix("display")
                     .tag("StretchXDisplay"),
                    serviceConnection,
                    true
            );

            serviceBound = false;
        }

        super.onDestroy();
    }
}
