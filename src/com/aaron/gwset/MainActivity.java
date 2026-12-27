package com.aaron.gwset;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.DhcpInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private WifiManager wm;
    private TextView tvStatus;
    private TextView tvMsg;
    private LinearLayout listBox;

    private static String intToIp(int i) {
        return (i & 0xff) + "." + ((i >> 8) & 0xff) + "." + ((i >> 16) & 0xff) + "." + ((i >> 24) & 0xff);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = 40;
        root.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("Wi-Fi 连接");
        title.setTextSize(24);
        root.addView(title);

        tvStatus = new TextView(this);
        tvStatus.setTextSize(18);
        root.addView(tvStatus);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        Button btnScan = new Button(this);
        btnScan.setText("扫描");
        btnScan.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doScan(); }
        });
        row.addView(btnScan);

        Button btnIp = new Button(this);
        btnIp.setText("IP 设置");
        btnIp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, StaticIpActivity.class));
            }
        });
        row.addView(btnIp);

        Button btnToggle = new Button(this);
        btnToggle.setText("Wi-Fi 开关");
        btnToggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                wm.setWifiEnabled(!wm.isWifiEnabled());
                new Handler().postDelayed(new Runnable() {
                    public void run() { refreshStatus(); doScan(); }
                }, 2500);
            }
        });
        row.addView(btnToggle);

        root.addView(row);

        tvMsg = new TextView(this);
        tvMsg.setTextSize(16);
        root.addView(tvMsg);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        if (wm != null && wm.isWifiEnabled()) {
            doScan();
        } else {
            tvMsg.setText("Wi-Fi 已关闭，按「Wi-Fi 开关」打开。");
        }
    }

    private void refreshStatus() {
        try {
            boolean en = wm.isWifiEnabled();
            WifiInfo wi = wm.getConnectionInfo();
            String s = "Wi-Fi " + (en ? "开" : "关");
            if (wi != null && wi.getNetworkId() != -1) {
                String ssid = wi.getSSID();
                if (ssid != null) ssid = ssid.replace("\"", "");
                int ip = wi.getIpAddress();
                DhcpInfo di = wm.getDhcpInfo();
                String gw = (di != null && di.gateway != 0) ? intToIp(di.gateway) : "?";
                s += "  |  " + ssid + "  IP " + (ip != 0 ? intToIp(ip) : "?") + "  网关 " + gw;
            } else {
                s += "  |  未连接";
            }
            tvStatus.setText(s);
        } catch (Exception e) {
            tvStatus.setText("状态读取失败: " + e);
        }
    }

    private void doScan() {
        if (wm == null || !wm.isWifiEnabled()) { tvMsg.setText("Wi-Fi 已关闭"); return; }
        try {
            wm.startScan();
            tvMsg.setText("扫描中…");
        } catch (Exception e) {
            tvMsg.setText("扫描失败: " + e);
            return;
        }
        new Handler().postDelayed(new Runnable() {
            public void run() {
                List<ScanResult> res;
                try {
                    res = wm.getScanResults();
                } catch (Exception e) {
                    tvMsg.setText("取扫描结果失败: " + e);
                    return;
                }
                renderList(res);
            }
        }, 2500);
    }

    private int findConfigured(String ssid) {
        try {
            List<WifiConfiguration> list = wm.getConfiguredNetworks();
            if (list == null) return -1;
            for (WifiConfiguration c : list) {
                if (c.SSID != null && c.SSID.equals("\"" + ssid + "\"")) return c.networkId;
            }
        } catch (Exception e) {
            // ignore
        }
        return -1;
    }

    private static boolean isSecured(ScanResult r) {
        return r.capabilities != null && (r.capabilities.contains("WPA") || r.capabilities.contains("WEP")
                || r.capabilities.contains("SAE") || r.capabilities.contains("EAP"));
    }

    private void renderList(List<ScanResult> res) {
        listBox.removeAllViews();
        if (res == null) { tvMsg.setText("没有扫描结果（需要定位权限）"); return; }
        Map<String, ScanResult> best = new HashMap<String, ScanResult>();
        for (ScanResult r : res) {
            if (r.SSID == null || r.SSID.length() == 0) continue;
            ScanResult prev = best.get(r.SSID);
            if (prev == null || r.level > prev.level) best.put(r.SSID, r);
        }
        final List<ScanResult> arr = new ArrayList<ScanResult>(best.values());
        Collections.sort(arr, new Comparator<ScanResult>() {
            public int compare(ScanResult a, ScanResult b) { return b.level - a.level; }
        });
        tvMsg.setText("扫描到 " + arr.size() + " 个网络（点一个连接）");

        for (int i = 0; i < arr.size(); i++) {
            final ScanResult r = arr.get(i);
            Button b = new Button(this);
            int lvl = 0;
            try { lvl = WifiManager.calculateSignalLevel(r.level, 5) + 1; } catch (Exception e) { lvl = 0; }
            String mark = (findConfigured(r.SSID) >= 0) ? "[已保存] " : "";
            b.setText(mark + r.SSID + "   信号 " + lvl + "/5   " + (isSecured(r) ? "加密" : "开放"));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onClickNetwork(r); }
            });
            listBox.addView(b);
        }
    }

    private void onClickNetwork(final ScanResult r) {
        int id = findConfigured(r.SSID);
        if (id >= 0) {
            directConnect(id, r.SSID);
            return;
        }
        if (isSecured(r)) {
            showPasswordDialog(r);
        } else {
            connect(r.SSID, null);
        }
    }

    private void showPasswordDialog(final ScanResult r) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = 40;
        box.setPadding(p, p, p, p);
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        et.setSingleLine(true);
        box.addView(et);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("连接到 " + r.SSID)
                .setView(box)
                .setPositiveButton("连接", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        connect(r.SSID, et.getText().toString());
                    }
                })
                .setNegativeButton("取消", null)
                .create();
        dlg.show();

        final Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
        et.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int keyCode, KeyEvent ev) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    pos.requestFocus();
                    return true;
                }
                return false;
            }
        });
        pos.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int keyCode, KeyEvent ev) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    et.requestFocus();
                    return true;
                }
                return false;
            }
        });
    }

    private void directConnect(int netId, String ssid) {
        try {
            wm.disconnect();
            wm.enableNetwork(netId, true);
            wm.reconnect();
            tvMsg.setText("正在连接 " + ssid + " …");
        } catch (Exception e) {
            tvMsg.setText("连接失败: " + e);
            return;
        }
        new Handler().postDelayed(new Runnable() {
            public void run() { refreshStatus(); }
        }, 5000);
    }

    private void connect(String ssid, String pw) {
        try {
            WifiConfiguration conf = new WifiConfiguration();
            conf.SSID = "\"" + ssid + "\"";
            if (pw != null) conf.preSharedKey = "\"" + pw + "\"";
            int netId = findConfigured(ssid);
            if (netId >= 0) {
                conf.networkId = netId;
                wm.updateNetwork(conf);
            } else {
                netId = wm.addNetwork(conf);
            }
            if (netId == -1) {
                tvMsg.setText("添加网络失败: " + ssid);
                return;
            }
            wm.disconnect();
            wm.enableNetwork(netId, true);
            wm.reconnect();
            tvMsg.setText("正在连接 " + ssid + " …");
        } catch (Exception e) {
            tvMsg.setText("连接失败: " + e);
            return;
        }
        new Handler().postDelayed(new Runnable() {
            public void run() { refreshStatus(); }
        }, 5000);
    }
}
