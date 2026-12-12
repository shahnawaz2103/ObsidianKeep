package com.jto.onmnotes;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SafFsPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
