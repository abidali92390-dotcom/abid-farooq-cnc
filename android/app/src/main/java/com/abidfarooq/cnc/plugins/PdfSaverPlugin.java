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

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

@CapacitorPlugin(name = "PdfSaver")
public class PdfSaverPlugin extends Plugin {

    private byte[] pendingPdfBytes;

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

        if (pendingPdfBytes != null) {
            call.reject("ایک PDF پہلے سے محفوظ ہو رہی ہے۔");
            return;
        }

        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);

            if (bytes.length < 500 ||
                bytes[0] != '%' || bytes[1] != 'P' ||
                bytes[2] != 'D' || bytes[3] != 'F' ||
                bytes[4] != '-') {
                call.reject("Invalid or incomplete PDF data.");
                return;
            }

            pendingPdfBytes = bytes;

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
            pendingPdfBytes = null;
            call.reject(
                "Could not open PDF save dialog: " + e.getMessage(), e
            );
        }
    }

    @ActivityCallback
    private void handleSaveResult(PluginCall call, ActivityResult result) {
        if (call == null) {
            pendingPdfBytes = null;
            return;
        }

        if (result.getResultCode() != Activity.RESULT_OK ||
            result.getData() == null ||
            result.getData().getData() == null) {

            pendingPdfBytes = null;

            JSObject cancelled = new JSObject();
            cancelled.put("success", false);
            cancelled.put("cancelled", true);
            call.resolve(cancelled);
            return;
        }

        Uri uri = result.getData().getData();
        byte[] bytes = pendingPdfBytes;
        pendingPdfBytes = null;

        if (bytes == null || bytes.length < 500) {
            call.reject("PDF data was not available for saving.");
            return;
        }

        try {
            // پہلے مکمل فائل لکھیں اور OutputStream بند ہونے دیں۔
            try (OutputStream output =
                     getContext().getContentResolver()
                         .openOutputStream(uri, "w")) {

                if (output == null) {
                    throw new Exception(
                        "Selected save location is not writable."
                    );
                }

                output.write(bytes);
                output.flush();
            }

            // بند ہونے کے بعد دوبارہ پڑھ کر اصل فائل کی تصدیق۔
            long verifiedBytes = 0;
            byte[] header = new byte[5];

            try (InputStream input =
                     getContext().getContentResolver()
                         .openInputStream(uri)) {

                if (input == null) {
                    throw new Exception(
                        "Saved PDF could not be reopened for verification."
                    );
                }

                int headerRead = 0;
                while (headerRead < header.length) {
                    int count = input.read(
                        header, headerRead, header.length - headerRead
                    );
                    if (count < 0) break;
                    headerRead += count;
                }

                if (headerRead != 5 ||
                    header[0] != '%' || header[1] != 'P' ||
                    header[2] != 'D' || header[3] != 'F' ||
                    header[4] != '-') {
                    throw new Exception(
                        "Saved file does not contain a valid PDF header."
                    );
                }

                verifiedBytes = headerRead;
                byte[] buffer = new byte[8192];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    verifiedBytes += count;
                }
            }

            if (verifiedBytes != bytes.length) {
                throw new Exception(
                    "PDF size mismatch. Expected " + bytes.length +
                    " bytes, saved " + verifiedBytes + " bytes."
                );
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
        }
    }
}
