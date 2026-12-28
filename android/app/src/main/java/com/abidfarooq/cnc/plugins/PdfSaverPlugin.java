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

import java.io.OutputStream;

@CapacitorPlugin(name = "PdfSaver")
public class PdfSaverPlugin extends Plugin {

    private byte[] pendingPdfBytes;

    @PluginMethod
    public void savePdf(PluginCall call) {
        String data = call.getString("data");
        String fileName = call.getString("fileName", "Farooq-Patwari-Report.pdf");

        if (data == null || data.isEmpty()) {
            call.reject("PDF data is missing.");
            return;
        }

        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);

            if (bytes.length < 100 ||
                bytes[0] != '%' || bytes[1] != 'P' ||
                bytes[2] != 'D' || bytes[3] != 'F') {
                call.reject("Invalid PDF data.");
                return;
            }

            pendingPdfBytes = bytes;

            String safeName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (!safeName.toLowerCase().endsWith(".pdf")) {
                safeName += ".pdf";
            }

            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_TITLE, safeName);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION |
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

            startActivityForResult(call, intent, "handleSaveResult");

        } catch (Exception e) {
            pendingPdfBytes = null;
            call.reject("Could not open PDF save dialog: " + e.getMessage(), e);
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

        if (bytes == null || bytes.length == 0) {
            call.reject("PDF data was not available for saving.");
            return;
        }

        try (OutputStream output =
                 getContext().getContentResolver().openOutputStream(uri, "w")) {

            if (output == null) {
                call.reject("Could not open the selected save location.");
                return;
            }

            output.write(bytes);
            output.flush();

            JSObject saved = new JSObject();
            saved.put("success", true);
            saved.put("uri", uri.toString());
            call.resolve(saved);

        } catch (Exception e) {
            call.reject("PDF could not be saved: " + e.getMessage(), e);
        }
    }
}
