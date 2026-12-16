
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

    @Override
    protected boolean onTransact(
            int code,
            Parcel data,
            Parcel reply,
            int flags
    ) throws RemoteException {

        if (code == 1) {
            data.enforceInterface(DESCRIPTOR);

            try {
                Process process = Runtime.getRuntime().exec(
                        new String[]{
                                "sh", "-c", "wm size; wm density"
                        }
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
                            "Perintah gagal, exit code: " + exitCode
                    );
                }

                reply.writeNoException();
                reply.writeString(output.toString());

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
