package com.thedynamiclinker.yhwh.health;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

/** A one-use local handoff. No URI grants, background reads or incoming extras. */
public final class ShareTodayActivity extends Activity {
    private static final String CALLER = "org.rootenterprise.ancestral";
    // Published Ancestral identity from the signed Android suite catalog.
    private static final String CERT = "e48dd44809dbb89185f923e283a41052b1b0f845094620c1c003a215538ba511";
    private AlertDialog prompt;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        if (!authorized()) { finish(); return; }

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ZoneId zone = ZoneId.systemDefault();
        Instant now = Instant.now();
        LocalDate date = now.atZone(zone).toLocalDate();
        WalkStore store = new WalkStore(this);
        SleepLog sleep = new SleepLog(getSharedPreferences("sleep_sessions", MODE_PRIVATE));
        TodayTotals totals = TodayTotals.at(now, zone, store.recentDays(date, 1), sleep.latest());
        String day = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
        String walk = totals.steps() < 0 ? "No reading" : String.valueOf(totals.steps());
        String rest = totals.sleepMinutes() < 0 ? "No reading" :
                totals.sleepMinutes() + " min" + (totals.incomplete() ? " (incomplete)" : "");
        boolean available = totals.steps() >= 0 || totals.sleepMinutes() >= 0;
        String detail = available
                ? "Only the date and the readings shown here will be sent to Ancestral on this phone. You’ll be asked each time."
                : "No readings to share yet. Try again after a walk or when your sleep estimate arrives.";

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(available ? "Share today with Ancestral?" : "YHWH Health")
                .setMessage(day + " · Since midnight\n\nPhone steps   " + walk
                        + "\nEstimated sleep   " + rest + "\n\n" + detail)
                .setNegativeButton(available ? android.R.string.cancel : android.R.string.ok, (d, which) -> finish())
                .setOnCancelListener(d -> finish());
        if (available) builder.setPositiveButton("Share once", (d, which) -> {
            // Share exactly what was reviewed. Midnight or a changed time zone
            // invalidates the preview, even if the user left the dialog open.
            if (authorized() && zone.equals(ZoneId.systemDefault()) && date.equals(LocalDate.now(zone))) {
                Intent data = new Intent().putExtra("date", date.toString());
                if (totals.steps() >= 0) data.putExtra("steps", totals.steps());
                if (totals.sleepMinutes() >= 0) {
                    data.putExtra("sleepMinutes", totals.sleepMinutes());
                    data.putExtra("sleepEstimatedIncomplete", totals.incomplete());
                }
                setResult(RESULT_OK, data);
            }
            finish();
        });
        prompt = builder.create();
        prompt.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        prompt.show();
        if (available) prompt.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }

    @SuppressWarnings("deprecation")
    private boolean authorized() {
        if (!"com.thedynamiclinker.yhwh.health.mobile".equals(getPackageName())
                || !CALLER.equals(getCallingPackage())
                || !(CALLER + ".READ_TODAY").equals(getIntent().getAction())) return false;
        PackageManager pm = getPackageManager();
        try {
            byte[] expected = new byte[32];
            for (int i = 0; i < expected.length; i++) {
                expected[i] = (byte) Integer.parseInt(CERT.substring(2*i, 2*i+2), 16);
            }
            if (Build.VERSION.SDK_INT >= 28) {
                return pm.hasSigningCertificate(CALLER, expected, PackageManager.CERT_INPUT_SHA256);
            }
            Signature[] signatures = pm.getPackageInfo(CALLER, PackageManager.GET_SIGNATURES).signatures;
            return signatures != null && signatures.length == 1 && MessageDigest.isEqual(expected,
                    MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()));
        } catch (PackageManager.NameNotFoundException | NoSuchAlgorithmException | RuntimeException ignored) {
            return false;
        }
    }

    @Override protected void onDestroy() {
        if (prompt != null) prompt.dismiss();
        super.onDestroy();
    }
}
