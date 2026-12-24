package com.example.forcestopall;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.util.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private TextView status;
    private Button button;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 48);
        button = new Button(this);
        button.setText("FORCE STOP ALL APPS");
        status = new TextView(this);
        status.setText("Start Shizuku first, then press the button.");
        box.addView(button);
        box.addView(status);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        button.setOnClickListener(v -> start());
    }

    private void start() {
        if (!Shizuku.pingBinder()) {
            status.setText("Shizuku is not running. Open Shizuku and start it.");
            return;
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1);
            status.setText("Allow the permission, then press the button again.");
            return;
        }
        button.setEnabled(false);
        status.setText("Stopping apps...");
        new Thread(this::stopAll).start();
    }

    private Set<String> protectedApps() {
        Set<String> keep = new HashSet<>();
        keep.add(getPackageName());
        keep.add("moe.shizuku.privileged.api");
        String keyboard = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        if (keyboard != null) keep.add(keyboard.split("/")[0]);
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo launcher = getPackageManager()
                .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        if (launcher != null) keep.add(launcher.activityInfo.packageName);
        return keep;
    }

    private List<String> run(String... command) throws Exception {
        Process p = Shizuku.newProcess(command, null, null);
        List<String> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) lines.add(line);
        }
        if (p.waitFor() != 0) throw new IOException("Command failed: " + String.join(" ", command));
        return lines;
    }

    private void stopAll() {
        String result;
        try {
            Set<String> keep = protectedApps();
            int stopped = 0, failed = 0;
            for (String line : run("pm", "list", "packages", "-3", "--user", "current")) {
                String name = line.replace("package:", "").trim();
                if (name.isEmpty() || keep.contains(name)) continue;
                try {
                    run("am", "force-stop", "--user", "current", name);
                    stopped++;
                } catch (Exception e) {
                    failed++;
                }
            }
            result = "Force stopped: " + stopped + "\nFailed: " + failed;
        } catch (Exception e) {
            result = "Error: " + e.getMessage();
        }
        String text = result;
        runOnUiThread(() -> {
            status.setText(text);
            button.setEnabled(true);
        });
    }
}
