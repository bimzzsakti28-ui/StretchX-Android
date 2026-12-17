
package com.stretchx.app;

import android.app.Activity;
import android.app.AlertDialog;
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
import android.widget.RadioGroup;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static final int TRANSACTION_RESTORE = 3;
    private static final int TRANSACTION_APPLY = 4;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private SharedPreferences preferences;
    private RadioGroup radioRatio;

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
                ComponentName name,
                IBinder service
        ) {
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
        radioRatio = findViewById(R.id.radioRatio);

        Button btnShizuku = findViewById(R.id.btnShizuku);
        Button btnAuto = findViewById(R.id.btnAuto);
        Button btnAlways = findViewById(R.id.btnAlways);
        Button btnRestore = findViewById(R.id.btnRestore);
        Button btnApplyStretch = findViewById(R.id.btnApplyStretch);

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

        btnAuto.setOnClickListener(v -> saveDisplayBackup());
        btnAlways.setOnClickListener(v -> showBackupStatus());
        btnRestore.setOnClickListener(v -> confirmRestore());
        btnApplyStretch.setOnClickListener(v -> applySelectedPreset());
    }

    private void applySelectedPreset() {
        if (!preferences.contains("display_backup")) {
            txtStatus.setText(
                    "Buat backup layar terlebih dahulu."
            );
            return;
        }

        if (displayBinder == null || !displayBinder.isBinderAlive()) {
            txtStatus.setText(
                    "Hubungkan Shizuku terlebih dahulu."
            );
            return;
        }

        int selectedId = radioRatio.getCheckedRadioButtonId();

        int numerator;
        int denominator;
        String preset;

        if (selectedId == R.id.ratio_16_9) {
            numerator = 16;
            denominator = 9;
            preset = "16:9";
        } else if (selectedId == R.id.ratio_16_10) {
            numerator = 16;
            denominator = 10;
            preset = "16:10";
        } else if (selectedId == R.id.ratio_3_2) {
            numerator = 3;
            denominator = 2;
            preset = "3:2";
        } else if (selectedId == R.id.ratio_4_3) {
            numerator = 4;
            denominator = 3;
            preset = "4:3";
        } else if (selectedId == R.id.ratio_5_4) {
            numerator = 5;
            denominator = 4;
            preset = "5:4";
        } else {
            txtStatus.setText("Pilih preset terlebih dahulu.");
            return;
        }

        String backup = preferences.getString(
                "display_backup", ""
        );

        Matcher physicalSize = Pattern.compile(
                "Physical size:\\s*(\\d+)x(\\d+)"
        ).matcher(backup);

        if (!physicalSize.find()) {
            txtStatus.setText("Data ukuran fisik backup tidak valid.");
            return;
        }

        try {
            int physicalWidth = Integer.parseInt(
                    physicalSize.group(1)
            );

            int physicalHeight = Integer.parseInt(
                    physicalSize.group(2)
            );

            int landscapeHeight = Math.min(
                    physicalWidth, physicalHeight
            );

            int[] resolution = StretchCalculator.calculate(
                    landscapeHeight, numerator, denominator
            );

            int targetWidth = landscapeHeight;
            int targetHeight = resolution[0];

            if (targetWidth > physicalWidth
                    || targetHeight > physicalHeight) {
                txtStatus.setText("Resolusi target melebihi ukuran fisik.");
                return;
            }

            new AlertDialog.Builder(this)
                    .setTitle("Konfirmasi APPLY STRETCH")
                    .setMessage(
                            "Preset: " + preset
                            + "\nResolusi target: "
                            + targetWidth + " x " + targetHeight
                            + "\n\nBackup awal tidak akan ditimpa."
                            + "\n\nLanjutkan?"
                    )
                    .setNegativeButton(
                            "Batal",
                            (dialog, which) -> dialog.dismiss()
                    )
                    .setPositiveButton(
                            "APPLY",
                            (dialog, which) -> executeApply(
                                    physicalWidth,
                                    physicalHeight,
                                    targetWidth,
                                    targetHeight
                            )
                    )
                    .show();

        } catch (Exception e) {
            txtStatus.setText(
                    "Kalkulasi gagal: " + e.getMessage()
            );
        }
    }

    private void executeApply(
            int physicalWidth,
            int physicalHeight,
            int width,
            int height
    ) {
        txtStatus.setText("Menerapkan resolusi...");

        new Thread(() -> {
            String result;

            try {
                result = requestApply(
                        physicalWidth,
                        physicalHeight,
                        width,
                        height
                );
            } catch (Exception e) {
                result = "APPLY gagal: " + e.getMessage();
            }

            String finalResult = result;

            handler.post(() ->
                    txtStatus.setText(finalResult)
            );

        }).start();
    }

    private String requestApply(
            int physicalWidth,
            int physicalHeight,
            int width,
            int height
    ) throws Exception {

        IBinder binder = displayBinder;

        if (binder == null || !binder.isBinderAlive()) {
            throw new Exception("Display Service belum terhubung");
        }

        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();

        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(physicalWidth);
            data.writeInt(physicalHeight);
            data.writeInt(width);
            data.writeInt(height);

            boolean sent = binder.transact(
                    TRANSACTION_APPLY,
                    data,
                    reply,
                    0
            );

            if (!sent) {
                throw new Exception("Transaksi APPLY gagal");
            }

            reply.readException();
            return reply.readString();

        } finally {
            data.recycle();
            reply.recycle();
        }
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

    private String requestService(int transaction)
            throws Exception {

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

    private String requestRestore(
            int physicalWidth,
            int physicalHeight,
            int physicalDensity,
            boolean sizeOverride,
            int width,
            int height,
            boolean densityOverride,
            int density
    ) throws Exception {

        IBinder binder = displayBinder;

        if (binder == null || !binder.isBinderAlive()) {
            throw new Exception("Display Service belum terhubung");
        }

        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();

        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(physicalWidth);
            data.writeInt(physicalHeight);
            data.writeInt(physicalDensity);
            data.writeInt(sizeOverride ? 1 : 0);
            data.writeInt(width);
            data.writeInt(height);
            data.writeInt(densityOverride ? 1 : 0);
            data.writeInt(density);

            boolean sent = binder.transact(
                    TRANSACTION_RESTORE, data, reply, 0
            );

            if (!sent) {
                throw new Exception("Transaksi Restore gagal");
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
                result = "INFORMASI LAYAR\n\n"
                        + requestService(TRANSACTION_INFO);
            } catch (Exception e) {
                result = "Error: " + e.getMessage();
            }

            String finalResult = result;
            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
    }

    private void saveDisplayBackup() {
        if (preferences.contains("display_backup")) {
            txtStatus.setText("Backup sudah ada. Tidak ditimpa.");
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

                if (!preferences.edit()
                        .putString("display_backup", result)
                        .commit()) {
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
                    "BACKUP TERSIMPAN\n\n" + backup
            );
        } else {
            txtStatus.setText("Belum ada backup layar.");
        }
    }

    private void confirmRestore() {
        if (!preferences.contains("display_backup")) {
            txtStatus.setText("Belum ada backup untuk dipulihkan.");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Konfirmasi Restore")
                .setMessage(
                        "StretchX akan mengembalikan konfigurasi "
                        + "layar berdasarkan backup tersimpan. "
                        + "Lanjutkan?"
                )
                .setNegativeButton(
                        "Batal",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Restore",
                        (dialog, which) -> executeRestore()
                )
                .show();
    }

    private void executeRestore() {
        if (displayBinder == null || !displayBinder.isBinderAlive()) {
            txtStatus.setText(
                    "Hubungkan Shizuku terlebih dahulu."
            );
            return;
        }

        String backup = preferences.getString(
                "display_backup", ""
        );

        Matcher physicalSize = Pattern.compile(
                "Physical size:\\s*(\\d+)x(\\d+)"
        ).matcher(backup);

        Matcher physicalDensity = Pattern.compile(
                "Physical density:\\s*(\\d+)"
        ).matcher(backup);

        Matcher overrideSize = Pattern.compile(
                "Override size:\\s*(\\d+)x(\\d+)"
        ).matcher(backup);

        Matcher overrideDensity = Pattern.compile(
                "Override density:\\s*(\\d+)"
        ).matcher(backup);

        if (!physicalSize.find() || !physicalDensity.find()) {
            txtStatus.setText(
                    "Backup tidak valid. Restore dibatalkan."
            );
            return;
        }

        int physicalWidth;
        int physicalHeight;
        int physicalDpi;

        try {
            physicalWidth = Integer.parseInt(
                    physicalSize.group(1)
            );

            physicalHeight = Integer.parseInt(
                    physicalSize.group(2)
            );

            physicalDpi = Integer.parseInt(
                    physicalDensity.group(1)
            );

        } catch (Exception e) {
            txtStatus.setText("Data fisik backup tidak valid.");
            return;
        }

        boolean hasSizeOverride = overrideSize.find();
        boolean hasDensityOverride = overrideDensity.find();

        int width = 0;
        int height = 0;
        int density = 0;

        try {
            if (hasSizeOverride) {
                width = Integer.parseInt(overrideSize.group(1));
                height = Integer.parseInt(overrideSize.group(2));
            }

            if (hasDensityOverride) {
                density = Integer.parseInt(
                        overrideDensity.group(1)
                );
            }

        } catch (Exception e) {
            txtStatus.setText("Data backup tidak bisa dibaca.");
            return;
        }

        final int restorePhysicalWidth = physicalWidth;
        final int restorePhysicalHeight = physicalHeight;
        final int restorePhysicalDpi = physicalDpi;
        final int restoreWidth = width;
        final int restoreHeight = height;
        final int restoreDensity = density;

        txtStatus.setText("Memulihkan konfigurasi layar...");

        new Thread(() -> {
            String result;

            try {
                result = requestRestore(
                        restorePhysicalWidth,
                        restorePhysicalHeight,
                        restorePhysicalDpi,
                        hasSizeOverride,
                        restoreWidth,
                        restoreHeight,
                        hasDensityOverride,
                        restoreDensity
                );

            } catch (Exception e) {
                result = "Restore gagal: " + e.getMessage();
            }

            String finalResult = result;
            handler.post(() -> txtStatus.setText(finalResult));

        }).start();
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
