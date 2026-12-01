package com.pampatv.app;

import android.content.Intent;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "VlcPlayer")
public class VlcPlayerPlugin extends Plugin {
    @PluginMethod
    public void open(PluginCall call) {
        String url = call.getString("url");
        if (url == null || url.trim().isEmpty()) {
            call.reject("No se recibió una URL válida.");
            return;
        }
        Intent intent = new Intent(getContext(), VlcPlayerActivity.class);
        intent.putExtra("url", url);
        intent.putExtra("title", call.getString("title", "PampaTV"));
        intent.putExtra("userAgent", call.getString("userAgent", ""));
        intent.putExtra("referrer", call.getString("referrer", ""));
        getContext().startActivity(intent);
        call.resolve();
    }
}