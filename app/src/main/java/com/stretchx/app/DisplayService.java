
package com.stretchx.app;

import android.os.Binder;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    private boolean hasValue(
            String source,
            String regex,
            String expected
    ) {
        Matcher matcher = Pattern.compile(regex).matcher(source);

        return matcher.find()
                && matcher.group(1).equals(expected);
    }

    private boolean hasNoOverride(
            String source,
            String regex
    ) {
        return !Pattern.compile(regex).matcher(source).find();
    }

    private String applyDisplay(
            int physicalWidth,
            int physicalHeight,
            int width,
            int height
    ) throws Exception {

        if (physicalWidth < 200 || physicalWidth > 10000
                || physicalHeight < 200 || physicalHeight > 10000) {
            throw new Exception("Ukuran fisik tidak valid");
        }

        if (width < 200 || width > physicalWidth
                || height < 200 || height > physicalHeight) {
            throw new Exception("Resolusi target tidak valid");
        }

        String before = getDisplayBackup();

        boolean physicalOK = hasValue(
                before,
                "Physical size:\\s*(\\d+x\\d+)",
                physicalWidth + "x" + physicalHeight
        );

        boolean noOverride = hasNoOverride(
                before,
                "Override size:"
        );

        if (!physicalOK) {
            throw new Exception("Ukuran fisik berubah. APPLY dibatalkan.");
        }

        if (!noOverride) {
            throw new Exception(
                    "Masih ada Override size. Lakukan RESTORE dahulu."
            );
        }

        try {
            runCommand("wm size " + width + "x" + height);

            String actual = getDisplayBackup();

            boolean applied = hasValue(
                    actual,
                    "Override size:\\s*(\\d+x\\d+)",
                    width + "x" + height
            );

            if (applied) {
                return "APPLY BERHASIL\n\n"
                        + "Resolusi target: " + width + "x" + height
                        + "\n\nKONFIGURASI AKTUAL:\n" + actual;
            }

            runCommand("wm size reset");

            return "VERIFIKASI APPLY GAGAL\n"
                    + "Ukuran layar dicoba dikembalikan ke bawaan.\n\n"
                    + getDisplayBackup();

        } catch (Exception e) {
            try {
                runCommand("wm size reset");
            } catch (Exception ignored) {
                // Pemulihan otomatis gagal.
            }

            throw new Exception(
                    "APPLY gagal: " + e.getMessage()
                    + "\nPeriksa layar dan gunakan RESTORE jika perlu."
            );
        }
    }

    private String restoreDisplay(
            int physicalWidth,
            int physicalHeight,
            int physicalDensity,
            boolean sizeOverride,
            int width,
            int height,
            boolean densityOverride,
            int density
    ) throws Exception {

        if (physicalWidth < 200 || physicalWidth > 10000
                || physicalHeight < 200 || physicalHeight > 10000
                || physicalDensity < 50 || physicalDensity > 1000) {
            throw new Exception("Data fisik backup tidak valid");
        }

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

        if (sizeOverride) {
            runCommand("wm size " + width + "x" + height);
        } else {
            runCommand("wm size reset");
        }

        if (densityOverride) {
            runCommand("wm density " + density);
        } else {
            runCommand("wm density reset");
        }

        String actual = getDisplayBackup();

        boolean physicalSizeOK = hasValue(
                actual,
                "Physical size:\\s*(\\d+x\\d+)",
                physicalWidth + "x" + physicalHeight
        );

        boolean physicalDensityOK = hasValue(
                actual,
                "Physical density:\\s*(\\d+)",
                String.valueOf(physicalDensity)
        );

        boolean sizeOK = sizeOverride
                ? hasValue(
                        actual,
                        "Override size:\\s*(\\d+x\\d+)",
                        width + "x" + height
                )
                : hasNoOverride(actual, "Override size:");

        boolean densityOK = densityOverride
                ? hasValue(
                        actual,
                        "Override density:\\s*(\\d+)",
                        String.valueOf(density)
                )
                : hasNoOverride(actual, "Override density:");

        if (!physicalSizeOK || !physicalDensityOK
                || !sizeOK || !densityOK) {
            return "VERIFIKASI RESTORE GAGAL\n\n"
                    + "Konfigurasi aktual tidak cocok dengan backup."
                    + "\n\nKONFIGURASI AKTUAL:\n" + actual;
        }

        return "RESTORE TERVERIFIKASI\n\n"
                + "Semua konfigurasi cocok dengan backup."
                + "\n\nKONFIGURASI AKTUAL:\n" + actual;
    }

    @Override
    protected boolean onTransact(
            int code,
            Parcel data,
            Parcel reply,
            int flags
    ) throws RemoteException {

        if (code >= 1 && code <= 4) {
            data.enforceInterface(DESCRIPTOR);

            try {
                String result;

                if (code == 4) {
                    int physicalWidth = data.readInt();
                    int physicalHeight = data.readInt();
                    int width = data.readInt();
                    int height = data.readInt();

                    result = applyDisplay(
                            physicalWidth,
                            physicalHeight,
                            width,
                            height
                    );

                } else if (code == 3) {
                    int physicalWidth = data.readInt();
                    int physicalHeight = data.readInt();
                    int physicalDensity = data.readInt();

                    boolean sizeOverride = data.readInt() != 0;
                    int width = data.readInt();
                    int height = data.readInt();

                    boolean densityOverride = data.readInt() != 0;
                    int density = data.readInt();

                    result = restoreDisplay(
                            physicalWidth,
                            physicalHeight,
                            physicalDensity,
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
