package com.pampatv.app;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        registerPlugin(VlcPlayerPlugin.class);
        super.onCreate(savedInstanceState);
    }
}