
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
import android.content.SharedPreferences;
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

    private static final int TRANSACTION_INFO = 1;
    private static final int TRANSACTION_BACKUP = 2;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private SharedPreferences preferences;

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
            serviceBound = true;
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

        preferences = getSharedPreferences(
                "StretchXBackup", MODE_PRIVATE
        );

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
                saveDisplayBackup());

        btnAlways.setOnClickListener(v ->
                showBackupStatus());

        btnRestore.setOnClickListener(v ->
                showBackupStatus());
    }

    private void connectDisplayService() {
        if (serviceBound && displayBinder != null) {
            checkDisplayInfo();
            return;
        }

        if (!Shizuku.pingBinder()) {
            txtStatus.setText("Shizuku belum aktif");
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
            Shizuku.bindUserService(args, serviceConnection);
        } catch (Exception e) {
            txtStatus.setText(
                    "Gagal menghubungkan: " + e.getMessage()
            );
        }
    }

    private String requestService(int transaction) throws Exception {
        IBinder binder = displayBinder;

        if (binder == null || !binder.isBinderAlive()) {
            throw new Exception("Display Service belum terhubung");
        }

        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();

        try {
            data.writeInterfaceToken(DESCRIPTOR);

            boolean sent = binder.transact(
                    transaction, data, reply, 0
            );

            if (!sent) {
                throw new Exception("Transaksi Binder gagal");
            }

            reply.readException();
            return reply.readString();

        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    private void checkDisplayInfo() {
        txtStatus.setText("Memeriksa informasi layar...");

        new Thread(() -> {
            String result;

            try {
                result = requestService(TRANSACTION_INFO);
                result = "INFORMASI LAYAR\n\n" + result;
            } catch (Exception e) {
                result = "Error: " + e.getMessage();
            }

            String finalResult = result;
            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
    }

    private void saveDisplayBackup() {
        if (preferences.contains("display_backup")) {
            txtStatus.setText(
                    "Backup sudah ada. Tidak ditimpa."
            );
            return;
        }

        if (displayBinder == null) {
            txtStatus.setText(
                    "Hubungkan Shizuku terlebih dahulu."
            );
            return;
        }

        txtStatus.setText("Membuat backup layar...");

        new Thread(() -> {
            String result;

            try {
                result = requestService(TRANSACTION_BACKUP);

                if (result == null || result.trim().isEmpty()) {
                    throw new Exception("Data backup kosong");
                }

                boolean saved = preferences.edit()
                        .putString("display_backup", result)
                        .commit();

                if (!saved) {
                    throw new Exception("Gagal menyimpan backup");
                }

                result = "Backup berhasil disimpan:\n\n" + result;

            } catch (Exception e) {
                result = "Backup gagal: " + e.getMessage();
            }

            String finalResult = result;
            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
    }

    private void showBackupStatus() {
        if (preferences.contains("display_backup")) {
            String backup = preferences.getString(
                    "display_backup", ""
            );

            txtStatus.setText(
                    "BACKUP TERSIMPAN\n\n" + backup +
                    "\n\nRestore belum diaktifkan."
            );
        } else {
            txtStatus.setText("Belum ada backup layar.");
        }
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(
                permissionListener
        );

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
