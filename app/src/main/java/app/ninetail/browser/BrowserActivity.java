package app.ninetail.browser;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.Intent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class BrowserActivity extends Activity {
    private static final int INK = Color.rgb(20, 20, 28);
    private static final int SURFACE = Color.rgb(34, 35, 47);
    private static final int ACCENT = Color.rgb(255, 174, 78);

    private GeckoRuntime runtime;
    private GeckoSession session;
    private GeckoView browser;
    private EditText address;
    private TextView status;
    private boolean canGoBack;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(INK);
        getWindow().setNavigationBarColor(INK);
        getWindow().getDecorView().setSystemUiVisibility(0);

        runtime = GeckoRuntime.create(this);
        session = new GeckoSession();
        session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public void onCanGoBack(GeckoSession currentSession, boolean value) {
                canGoBack = value;
            }
        });
        session.open(runtime);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(INK);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(10), dp(10), dp(8));
        top.setBackgroundColor(INK);

        TextView brand = new TextView(this);
        brand.setText("9tail");
        brand.setTextColor(ACCENT);
        brand.setTextSize(20);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setPadding(0, 0, dp(9), 0);
        top.addView(brand, new LinearLayout.LayoutParams(-2, dp(46)));

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(14);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY);
        address.setHint("Search or enter address");
        address.setPadding(dp(12), 0, dp(12), 0);
        address.setBackground(roundBackground(SURFACE, 24));
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        top.addView(address, new LinearLayout.LayoutParams(0, dp(46), 1));

        Button go = button("Go");
        go.setOnClickListener(v -> loadAddress());
        LinearLayout.LayoutParams goParams = new LinearLayout.LayoutParams(dp(54), dp(46));
        goParams.leftMargin = dp(7);
        top.addView(go, goParams);

        root.addView(top);

        browser = new GeckoView(this);
        browser.setSession(session);
        root.addView(browser, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(8), dp(7), dp(8), dp(7));
        controls.setBackgroundColor(SURFACE);

        addControl(controls, "Back", () -> safeNavigate(0));
        addControl(controls, "Forward", () -> safeNavigate(1));
        addControl(controls, "Home", this::goHome);
        addControl(controls, "Reload", () -> {
            if (session != null) session.reload();
        });
        addControl(controls, "New tab", () ->
            Toast.makeText(this, "Multiple tabs are coming in a later build.", Toast.LENGTH_SHORT).show()
        );
        root.addView(controls);

        status = new TextView(this);
        status.setText("Firefox engine • GeckoView");
        status.setTextColor(Color.LTGRAY);
        status.setTextSize(10);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(3), 0, dp(5));
        status.setBackgroundColor(SURFACE);
        root.addView(status);

        setContentView(root);

        address.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                loadAddress();
                return true;
            }
            return false;
        });

        Intent intent = getIntent();
        Uri incoming = intent == null ? null : intent.getData();
        if (incoming != null && ("http".equals(incoming.getScheme()) || "https".equals(incoming.getScheme()))) {
            address.setText(incoming.toString());
            session.loadUri(incoming.toString());
        } else {
            goHome();
        }
    }

    private void loadAddress() {
        String text = address.getText().toString().trim();
        if (text.isEmpty()) return;
        String target;
        if (text.matches("(?i)^https?://.*")) {
            target = text;
        } else if (text.matches("(?i)^[a-z0-9.-]+\\.[a-z]{2,}([/:?#].*)?$")) {
            target = "https://" + text;
        } else {
            try {
                target = "https://www.google.com/search?q=" +
                    URLEncoder.encode(text, StandardCharsets.UTF_8.name());
            } catch (Exception e) {
                target = "https://www.google.com/";
            }
        }
        address.setText(target);
        hideKeyboard();
        session.loadUri(target);
    }

    private void goHome() {
        address.setText("");
        session.loadUri("https://www.google.com/");
    }

    private void safeNavigate(int direction) {
        if (session == null) return;
        if (direction == 0) {
            if (canGoBack) session.goBack();
            else Toast.makeText(this, "No previous page", Toast.LENGTH_SHORT).show();
        } else {
            session.goForward();
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(address.getWindowToken(), 0);
            address.clearFocus();
        } catch (Exception ignored) { }
    }

    private void addControl(LinearLayout parent, String label, Runnable action) {
        Button b = button(label);
        b.setTextSize(11);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1);
        p.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(b, p);
        b.setOnClickListener(v -> action.run());
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setPadding(dp(3), 0, dp(3), 0);
        b.setBackground(roundBackground(Color.rgb(72, 58, 112), 14));
        return b;
    }

    private android.graphics.drawable.GradientDrawable roundBackground(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (session != null && canGoBack) {
            session.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (session != null) {
            session.close();
            session = null;
        }
        if (runtime != null) {
            runtime = null;
        }
        super.onDestroy();
    }
}
