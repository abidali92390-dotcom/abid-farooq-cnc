package com.abidfarooq.cnc.plugins;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

@CapacitorPlugin(name = "PdfSaver")
public class PdfSaverPlugin extends Plugin {

    private File pendingFile() {
        return new File(
            getContext().getCacheDir(),
            "farooq_pending_report.pdf"
        );
    }

    private boolean validPdf(File file) throws Exception {
        if (!file.isFile() || file.length() < 500) {
            return false;
        }

        byte[] header = new byte[5];

        try (InputStream in = new FileInputStream(file)) {
            if (in.read(header) != 5) return false;
        }

        if (header[0] != '%' || header[1] != 'P' ||
            header[2] != 'D' || header[3] != 'F' ||
            header[4] != '-') {
            return false;
        }

        try (FileInputStream in = new FileInputStream(file)) {
            long skip = Math.max(0, file.length() - 1024);
            while (skip > 0) {
                long n = in.skip(skip);
                if (n <= 0) break;
                skip -= n;
            }

            byte[] tail = new byte[1024];
            int count = in.read(tail);
            if (count <= 0) return false;

            String ending = new String(
                tail, 0, count,
                java.nio.charset.StandardCharsets.ISO_8859_1
            );

            return ending.contains("%%EOF");
        }
    }

    @PluginMethod
    public synchronized void savePdf(PluginCall call) {
        String data = call.getString("data");
        String fileName = call.getString(
            "fileName", "Farooq-Patwari-Report.pdf"
        );

        if (data == null || data.isEmpty()) {
            call.reject("PDF data is missing.");
            return;
        }

        File cache = pendingFile();

        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);

            if (bytes.length < 500 ||
                bytes[0] != '%' || bytes[1] != 'P' ||
                bytes[2] != 'D' || bytes[3] != 'F' ||
                bytes[4] != '-') {
                call.reject("Invalid or incomplete PDF data.");
                return;
            }

            if (cache.exists() && !cache.delete()) {
                call.reject("Previous temporary PDF could not be cleared.");
                return;
            }

            // Save complete PDF before opening Android document picker.
            try (FileOutputStream out = new FileOutputStream(cache)) {
                out.write(bytes);
                out.flush();
                out.getFD().sync();
            }

            if (cache.length() != bytes.length || !validPdf(cache)) {
                throw new Exception(
                    "Temporary PDF verification failed."
                );
            }

            String safeName = fileName.replaceAll(
                "[\\\\/:*?\"<>|]", "_"
            );

            if (!safeName.toLowerCase().endsWith(".pdf")) {
                safeName += ".pdf";
            }

            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_TITLE, safeName);
            intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION |
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );

            startActivityForResult(call, intent, "handleSaveResult");

        } catch (Exception e) {
            if (cache.exists()) cache.delete();
            call.reject(
                "PDF preparation failed: " + e.getMessage(), e
            );
        }
    }

    @ActivityCallback
    private void handleSaveResult(
        PluginCall call, ActivityResult result
    ) {
        File cache = pendingFile();

        if (call == null) {
            if (cache.exists()) cache.delete();
            return;
        }

        if (result.getResultCode() != Activity.RESULT_OK ||
            result.getData() == null ||
            result.getData().getData() == null) {

            if (cache.exists()) cache.delete();

            JSObject cancelled = new JSObject();
            cancelled.put("success", false);
            cancelled.put("cancelled", true);
            call.resolve(cancelled);
            return;
        }

        Uri uri = result.getData().getData();

        try {
            if (!validPdf(cache)) {
                throw new Exception(
                    "Cached PDF missing or damaged after save dialog."
                );
            }

            long expectedBytes = cache.length();

            try (
                InputStream input = new FileInputStream(cache);
                OutputStream output =
                    getContext().getContentResolver()
                        .openOutputStream(uri, "w")
            ) {
                if (output == null) {
                    throw new Exception("Destination is not writable.");
                }

                byte[] buffer = new byte[16384];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }

                output.flush();
            }

            long verifiedBytes = 0;
            byte[] header = new byte[5];
            byte[] tail = new byte[1024];
            int tailPosition = 0;
            int tailCount = 0;

            try (
                InputStream input =
                    getContext().getContentResolver()
                        .openInputStream(uri)
            ) {
                if (input == null) {
                    throw new Exception("Saved file could not be reopened.");
                }

                int headerRead = 0;
                while (headerRead < 5) {
                    int n = input.read(
                        header, headerRead, 5 - headerRead
                    );
                    if (n < 0) break;
                    headerRead += n;
                }

                if (headerRead != 5 ||
                    header[0] != '%' || header[1] != 'P' ||
                    header[2] != 'D' || header[3] != 'F' ||
                    header[4] != '-') {
                    throw new Exception("Saved PDF header is invalid.");
                }

                verifiedBytes = 5;

                byte[] buffer = new byte[16384];
                int n;

                while ((n = input.read(buffer)) != -1) {
                    verifiedBytes += n;

                    for (int i = 0; i < n; i++) {
                        tail[tailPosition] = buffer[i];
                        tailPosition = (tailPosition + 1) % tail.length;
                        if (tailCount < tail.length) tailCount++;
                    }
                }
            }

            if (verifiedBytes != expectedBytes) {
                throw new Exception(
                    "PDF size mismatch. Expected " + expectedBytes +
                    ", saved " + verifiedBytes
                );
            }

            StringBuilder ending = new StringBuilder();
            int start = (tailPosition - tailCount + tail.length)
                % tail.length;

            for (int i = 0; i < tailCount; i++) {
                ending.append((char) (tail[
                    (start + i) % tail.length
                ] & 255));
            }

            if (!ending.toString().contains("%%EOF")) {
                throw new Exception("Saved PDF EOF marker is missing.");
            }

            JSObject saved = new JSObject();
            saved.put("success", true);
            saved.put("uri", uri.toString());
            saved.put("bytesWritten", verifiedBytes);
            call.resolve(saved);

        } catch (Exception e) {
            call.reject(
                "PDF save verification failed: " + e.getMessage(), e
            );
        } finally {
            if (cache.exists()) cache.delete();
        }
    }
}
