package com.aaron.gwset;

import android.app.Activity;
import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class StaticIpActivity extends Activity {

    private EditText etIp, etPrefix, etGw, etDns;
    private TextView tvStatus;
    private Button btnApply, btnDhcp;
    private View[] chain;

    private static String intToIp(int i) {
        return (i & 0xff) + "." + ((i >> 8) & 0xff) + "." + ((i >> 16) & 0xff) + "." + ((i >> 24) & 0xff);
    }

    private static int maskToPrefix(int mask) {
        int p = 0;
        int m = mask;
        while (m != 0) { p += (m & 1); m = m >>> 1; }
        return p;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView sv = new ScrollView(this);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = 40;
        ll.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("IP 设置 · 静态 / DHCP");
        title.setTextSize(24);
        ll.addView(title);

        etIp = addRow(ll, "IP 地址");
        etPrefix = addRow(ll, "前缀长度（如 24）");
        etGw = addRow(ll, "网关");
        etDns = addRow(ll, "DNS");

        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo wi = wm.getConnectionInfo();
                if (wi != null && wi.getIpAddress() != 0) etIp.setText(intToIp(wi.getIpAddress()));
                DhcpInfo di = wm.getDhcpInfo();
                if (di != null) {
                    if (di.gateway != 0) etGw.setText(intToIp(di.gateway));
                    if (di.dns1 != 0) etDns.setText(intToIp(di.dns1));
                    if (di.netmask != 0) etPrefix.setText(String.valueOf(maskToPrefix(di.netmask)));
                }
            }
        } catch (Exception e) {
            // ignore prefill errors
        }
        if (etPrefix.getText().toString().trim().isEmpty()) etPrefix.setText("24");

        btnApply = new Button(this);
        btnApply.setText("应用静态 IP 并重启");
        btnApply.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { apply(); }
        });
        ll.addView(btnApply);

        btnDhcp = new Button(this);
        btnDhcp.setText("改用 DHCP 并重启");
        btnDhcp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { useDhcp(); }
        });
        ll.addView(btnDhcp);

        View.OnFocusChangeListener hl = new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundColor(hasFocus ? 0xFF00BCD4 : 0xFFD6D6D6);
            }
        };
        btnApply.setBackgroundColor(0xFFD6D6D6);
        btnApply.setOnFocusChangeListener(hl);
        btnDhcp.setBackgroundColor(0xFFD6D6D6);
        btnDhcp.setOnFocusChangeListener(hl);

        chain = new View[]{etIp, etPrefix, etGw, etDns, btnApply, btnDhcp};
        View.OnKeyListener nav = new View.OnKeyListener() {
            public boolean onKey(View v, int keyCode, KeyEvent ev) {
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    for (int i = 0; i < chain.length - 1; i++) {
                        if (chain[i] == v) { chain[i + 1].requestFocus(); return true; }
                    }
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    for (int i = 1; i < chain.length; i++) {
                        if (chain[i] == v) { chain[i - 1].requestFocus(); return true; }
                    }
                }
                return false;
            }
        };
        etIp.setOnKeyListener(nav);
        etPrefix.setOnKeyListener(nav);
        etGw.setOnKeyListener(nav);
        etDns.setOnKeyListener(nav);
        btnApply.setOnKeyListener(nav);
        btnDhcp.setOnKeyListener(nav);

        tvStatus = new TextView(this);
        tvStatus.setTextSize(16);
        tvStatus.setText("静态：填好字段后点「应用静态 IP 并重启」；\nDHCP：点「改用 DHCP 并重启」让路由器分配 IP/网关/DNS。");
        ll.addView(tvStatus);

        sv.addView(ll);
        setContentView(sv);
    }

    private EditText addRow(LinearLayout ll, String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(18);
        ll.addView(t);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setSingleLine(true);
        ll.addView(e);
        return e;
    }

    private String runSu(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            Process pr = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(pr.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            BufferedReader er = new BufferedReader(new InputStreamReader(pr.getErrorStream()));
            while ((line = er.readLine()) != null) sb.append("ERR: ").append(line).append('\n');
            int rc = pr.waitFor();
            sb.append("rc=").append(rc);
        } catch (Exception ex) {
            sb.append("EX: ").append(ex);
        }
        return sb.toString();
    }

    private static String norm(String s) {
        return s.trim().replace('。', '.').replace('．', '.').replace('，', '.').replace(" ", "");
    }

    private void apply() {
        String ip = norm(etIp.getText().toString());
        String pfx = norm(etPrefix.getText().toString());
        String gw = norm(etGw.getText().toString());
        String dns = norm(etDns.getText().toString());

        String cmd = "sh /data/local/tmp/gwset.sh static " + ip + " " + pfx + " " + gw + " " + dns;
        String out = runSu(cmd);
        tvStatus.setText(out);
        if (out.contains("OK:")) {
            tvStatus.append("\n已写入，正在重启使配置生效…");
            runSu("reboot");
        }
    }

    private void useDhcp() {
        String out = runSu("sh /data/local/tmp/gwset.sh dhcp");
        tvStatus.setText(out);
        if (out.contains("OK:")) {
            tvStatus.append("\n已写入 DHCP，正在重启使配置生效…");
            runSu("reboot");
        }
    }
}
