package com.abidfarooq.cnc;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;
import com.abidfarooq.cnc.plugins.DirectWhatsAppSharePlugin;
import com.abidfarooq.cnc.plugins.PdfSaverPlugin;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        registerPlugin(DirectWhatsAppSharePlugin.class);
        registerPlugin(PdfSaverPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
