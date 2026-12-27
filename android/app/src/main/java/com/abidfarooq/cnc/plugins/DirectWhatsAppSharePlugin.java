package com.abidfarooq.cnc.plugins;

import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Base64;

import androidx.core.content.FileProvider;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;

@CapacitorPlugin(name = "DirectWhatsAppShare")
public class DirectWhatsAppSharePlugin extends Plugin {

    @PluginMethod
    public void shareImage(PluginCall call) {
        String data = call.getString("data");
        String fileName = call.getString("fileName", "customer-bills.png");

        if (data == null || data.isEmpty()) {
            call.reject("PNG data is missing.");
            return;
        }

        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            if (bytes.length < 100) {
                call.reject("PNG file is invalid or empty.");
                return;
            }

            File folder = new File(getContext().getCacheDir(), "whatsapp-images");
            if (!folder.exists() && !folder.mkdirs()) {
                call.reject("Could not create image cache folder.");
                return;
            }

            String safeName = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
            if (!safeName.toLowerCase().endsWith(".png")) safeName += ".png";
            File output = new File(folder, UUID.randomUUID() + "-" + safeName);

            try (FileOutputStream stream = new FileOutputStream(output)) {
                stream.write(bytes);
                stream.flush();
            }

            Uri uri = FileProvider.getUriForFile(
                getContext(),
                getContext().getPackageName() + ".fileprovider",
                output
            );

            String packageName = "com.whatsapp";
            PackageManager pm = getContext().getPackageManager();

            try {
                pm.getPackageInfo(packageName, 0);
            } catch (PackageManager.NameNotFoundException e) {
                packageName = "com.whatsapp.w4b";
                pm.getPackageInfo(packageName, 0);
            }

            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/png");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setClipData(ClipData.newUri(
                getContext().getContentResolver(), safeName, uri
            ));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setPackage(packageName);

            getActivity().startActivity(intent);

            JSObject result = new JSObject();
            result.put("success", true);
            result.put("package", packageName);
            call.resolve(result);

        } catch (Exception e) {
            call.reject("WhatsApp image sharing failed: " + e.getMessage(), e);
        }
    }
}
