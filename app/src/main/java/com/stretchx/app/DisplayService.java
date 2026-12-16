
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
            throw new RuntimeException(
                    "Command gagal: " + command
            );
        }

        return output.toString().trim();
    }

    private String getDisplayBackup() throws Exception {
        String size = runCommand("wm size");
        String density = runCommand("wm density");

        return "BACKUP KONFIGURASI LAYAR\n\n"
                + "SIZE:\n" + size
                + "\n\nDENSITY:\n" + density;
    }

    @Override
    protected boolean onTransact(
            int code,
            Parcel data,
            Parcel reply,
            int flags
    ) throws RemoteException {

        if (code == 1 || code == 2) {
            data.enforceInterface(DESCRIPTOR);

            try {
                String result;

                if (code == 1) {
                    result = getDisplayBackup();
                } else {
                    result = "Perintah belum tersedia";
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
