
package com.stretchx.app;

import android.os.Binder;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class DisplayService extends Binder {

    private static final String DESCRIPTOR =
            "com.stretchx.app.IDisplayService";

    public DisplayService() {
        attachInterface(null, DESCRIPTOR);
    }

    private String runCommand(String command) throws Exception {
        Process process = Runtime.getRuntime().exec(
                new String[]{"sh", "-c", command}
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
        reader.close();

        if (exitCode != 0) {
            throw new Exception("Perintah gagal: " + command);
        }

        return output.toString().trim();
    }

    private String getDisplayInfo() throws Exception {
        String size = runCommand("wm size");
        String density = runCommand("wm density");

        return "INFORMASI LAYAR PERANGKAT\n\n"
                + "RESOLUSI:\n" + size
                + "\n\nDENSITY:\n" + density;
    }

    private String getDisplayBackup() throws Exception {
        String size = runCommand("wm size");
        String density = runCommand("wm density");

        return "BACKUP KONFIGURASI LAYAR\n\n"
                + "SIZE:\n" + size
                + "\n\nDENSITY:\n" + density;
    }

    private String restoreDisplay(
            boolean sizeOverride,
            int width,
            int height,
            boolean densityOverride,
            int density
    ) throws Exception {

        // Validasi seluruh data sebelum menjalankan perintah.
        if (sizeOverride) {
            if (width < 200 || width > 10000
                    || height < 200 || height > 10000) {
                throw new Exception("Ukuran backup tidak valid");
            }
        }

        if (densityOverride) {
            if (density < 50 || density > 1000) {
                throw new Exception("DPI backup tidak valid");
            }
        }

        // Pulihkan ukuran layar.
        if (sizeOverride) {
            runCommand("wm size " + width + "x" + height);
        } else {
            runCommand("wm size reset");
        }

        // Pulihkan density.
        if (densityOverride) {
            runCommand("wm density " + density);
        } else {
            runCommand("wm density reset");
        }

        // Verifikasi perintah dan tampilkan kondisi aktual.
        String actual = getDisplayBackup();

        return "PERINTAH RESTORE SELESAI\n\n"
                + "KONFIGURASI AKTUAL:\n\n"
                + actual;
    }

    @Override
    protected boolean onTransact(
            int code,
            Parcel data,
            Parcel reply,
            int flags
    ) throws RemoteException {

        if (code >= 1 && code <= 3) {
            data.enforceInterface(DESCRIPTOR);

            try {
                String result;

                if (code == 3) {
                    boolean sizeOverride = data.readInt() != 0;
                    int width = data.readInt();
                    int height = data.readInt();

                    boolean densityOverride = data.readInt() != 0;
                    int density = data.readInt();

                    result = restoreDisplay(
                            sizeOverride,
                            width,
                            height,
                            densityOverride,
                            density
                    );

                } else if (code == 1) {
                    result = getDisplayInfo();

                } else {
                    result = getDisplayBackup();
                }

                reply.writeNoException();
                reply.writeString(result);

            } catch (Exception e) {
                reply.writeException(
                        new RuntimeException(e.getMessage())
                );
            }

            return true;
        }

        return super.onTransact(code, data, reply, flags);
    }
}
