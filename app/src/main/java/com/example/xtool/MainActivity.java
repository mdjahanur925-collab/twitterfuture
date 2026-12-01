package com.example.xtool;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final String HOME = "https://x.com";
    private static final String LOGIN = "https://x.com/i/flow/login";
    private static final String MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0.0.0 Mobile Safari/537.36";
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0.0.0 Safari/537.36";

    private static final int REQ_PERMS = 100;
    private static final int REQ_WEB_PERM = 101;
    private static final int REQ_FILE = 201;

    private static final int BLUE = Color.parseColor("#1D9BF0");
    private static final int DARK = Color.parseColor("#0F1419");

    private WebView web;
    private ProgressBar progress;
    private PermissionRequest pendingWebPerm;
    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraPhotoUri;
    private int uaMode = 0; // 0 = phone default, 1 = Chrome mobile, 2 = desktop
    private String defaultUa;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(DARK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        root.addView(buildBar());

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminate(false);
        progress.setProgressTintList(ColorStateList.valueOf(BLUE));
        root.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        web = new WebView(this);
        setupWebView();
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        askBasicPermissions();
        web.loadUrl(HOME);
    }

    // ---------------------------------------------------------------- UI

    private View buildBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(DARK);
        bar.setPadding(dp(12), dp(8), dp(8), dp(8));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setOnClickListener(v -> web.loadUrl(HOME));
        bar.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView title = new TextView(this);
        title.setText("Twitter Future");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(10);
        bar.addView(title, tp);

        bar.addView(pill("2FA", v -> showTotpDialog()));
        bar.addView(pill("Cookie", v -> showCookieDialog()));
        final TextView more = pill("⋮", null);
        more.setOnClickListener(v -> showMenu(more));
        bar.addView(more);
        return bar;
    }

    private TextView pill(String text, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1E2732"));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), Color.parseColor("#2F3B47"));
        t.setBackground(bg);
        if (l != null) t.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(8);
        t.setLayoutParams(p);
        return t;
    }

    private void showMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "X home page");
        pm.getMenu().add(0, 2, 1, "Login page");
        pm.getMenu().add(0, 3, 2, "Reload");
        pm.getMenu().add(1, 11, 3, "Browser: phone default").setChecked(uaMode == 0);
        pm.getMenu().add(1, 12, 4, "Browser: Chrome mobile").setChecked(uaMode == 1);
        pm.getMenu().add(1, 13, 5, "Browser: Desktop").setChecked(uaMode == 2);
        pm.getMenu().setGroupCheckable(1, true, true);
        pm.getMenu().add(0, 4, 6, "Clear cookies & data");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    web.loadUrl(HOME);
                    break;
                case 2:
                    web.loadUrl(LOGIN);
                    break;
                case 3:
                    web.reload();
                    break;
                case 11:
                case 12:
                case 13:
                    uaMode = item.getItemId() - 11;
                    applyUa();
                    web.reload();
                    toast("Browser mode changed");
                    break;
                case 4:
                    confirmClear();
                    break;
                default:
                    break;
            }
            return true;
        });
        pm.show();
    }

    private void applyUa() {
        String ua = uaMode == 1 ? MOBILE_UA : (uaMode == 2 ? DESKTOP_UA : defaultUa);
        web.getSettings().setUserAgentString(ua);
    }

    // ---------------------------------------------------------------- WebView

    private void setupWebView() {
        WebSettings s = web.getSettings();
        defaultUa = s.getUserAgentString();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setSupportZoom(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String scheme = r.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                progress.setProgress(p);
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> resolveWebPermission(request, true));
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                return openFileChooser(cb, params);
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });
    }

    // ---------------------------------------------------------------- Permissions

    private boolean has(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private void askBasicPermissions() {
        List<String> need = new ArrayList<>();
        if (!has(Manifest.permission.CAMERA)) need.add(Manifest.permission.CAMERA);
        if (!has(Manifest.permission.RECORD_AUDIO)) need.add(Manifest.permission.RECORD_AUDIO);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERMS);
    }

    private void resolveWebPermission(PermissionRequest r, boolean mayAsk) {
        List<String> ok = new ArrayList<>();
        List<String> need = new ArrayList<>();
        for (String res : r.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) {
                if (has(Manifest.permission.CAMERA)) ok.add(res);
                else need.add(Manifest.permission.CAMERA);
            } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) {
                if (has(Manifest.permission.RECORD_AUDIO)) ok.add(res);
                else need.add(Manifest.permission.RECORD_AUDIO);
            }
        }
        if (!need.isEmpty() && mayAsk) {
            pendingWebPerm = r;
            requestPermissions(need.toArray(new String[0]), REQ_WEB_PERM);
        } else if (ok.isEmpty()) {
            r.deny();
        } else {
            r.grant(ok.toArray(new String[0]));
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_WEB_PERM && pendingWebPerm != null) {
            PermissionRequest r = pendingWebPerm;
            pendingWebPerm = null;
            resolveWebPermission(r, false);
        }
    }

    // ---------------------------------------------------------------- Photo / video upload

    private boolean openFileChooser(ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams params) {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        filePathCallback = cb;
        cameraPhotoUri = null;

        Intent pick = params.createIntent();
        List<Intent> extra = new ArrayList<>();

        if (has(Manifest.permission.CAMERA)) {
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, "TF_" + System.currentTimeMillis() + ".jpg");
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TwitterFuture");
                    cameraPhotoUri = getContentResolver().insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                } catch (Exception e) {
                    cameraPhotoUri = null;
                }
                if (cameraPhotoUri != null) {
                    Intent photo = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    photo.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                    extra.add(photo);
                }
            }
            extra.add(new Intent(MediaStore.ACTION_VIDEO_CAPTURE));
        }

        Intent chooser = Intent.createChooser(pick, "Choose file");
        if (!extra.isEmpty()) {
            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, extra.toArray(new Intent[0]));
        }
        try {
            startActivityForResult(chooser, REQ_FILE);
        } catch (Exception e) {
            filePathCallback = null;
            cb.onReceiveValue(null);
            return false;
        }
        return true;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FILE || filePathCallback == null) return;

        Uri[] result = null;
        if (res == RESULT_OK) {
            boolean hasData = data != null
                    && (data.getData() != null || data.getClipData() != null);
            if (hasData) {
                result = WebChromeClient.FileChooserParams.parseResult(res, data);
            } else if (cameraPhotoUri != null) {
                result = new Uri[]{cameraPhotoUri};
            }
        }
        boolean usedCamera = result != null && cameraPhotoUri != null
                && result.length == 1 && cameraPhotoUri.equals(result[0]);
        if (cameraPhotoUri != null && !usedCamera) {
            try {
                getContentResolver().delete(cameraPhotoUri, null, null);
            } catch (Exception ignored) {
            }
        }
        filePathCallback.onReceiveValue(result);
        filePathCallback = null;
        cameraPhotoUri = null;
    }

    // ---------------------------------------------------------------- Cookie import / export

    private String extractCookieValue(String cookieStr, String name) {
        if (cookieStr == null) return null;
        for (String part : cookieStr.split(";")) {
            String p = part.trim();
            if (p.startsWith(name + "=")) return p.substring(name.length() + 1);
        }
        return null;
    }

    private LinearLayout sectionFrame(int accentColor) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#141D26"));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), accentColor);
        l.setBackground(bg);
        return l;
    }

    private TextView actionButton(String text, int color, Runnable onClick) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(10));
        t.setBackground(bg);
        t.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        t.setLayoutParams(lp);
        return t;
    }

    private View gap(int heightDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(heightDp)));
        return v;
    }

    private void showCookieDialog() {
        final String cookie = CookieManager.getInstance().getCookie("https://x.com");
        final String authToken = extractCookieValue(cookie, "auth_token");
        final boolean loggedIn = authToken != null && !authToken.isEmpty();
        final int ORANGE = Color.parseColor("#FF9800");
        final int GREEN = Color.parseColor("#2E7D32");

        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(14));
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(DARK);
        boxBg.setCornerRadius(dp(16));
        box.setBackground(boxBg);
        scroll.addView(box);

        TextView header = new TextView(this);
        header.setText("🔐  Session & Token Manager");
        header.setTextColor(Color.parseColor("#3DDC84"));
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextSize(17);
        header.setPadding(0, 0, 0, dp(16));
        box.addView(header);

        // ---- auth token section ----
        LinearLayout tokenBox = sectionFrame(ORANGE);
        TextView tokenTitle = new TextView(this);
        tokenTitle.setText("⚡ EXTRACTED AUTH TOKEN (এই অ্যাপের সেশন)");
        tokenTitle.setTextColor(ORANGE);
        tokenTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tokenTitle.setTextSize(13);
        tokenBox.addView(tokenTitle);

        TextView tokenBody = new TextView(this);
        tokenBody.setTextIsSelectable(true);
        tokenBody.setTextSize(13);
        tokenBody.setPadding(0, dp(10), 0, dp(4));
        if (loggedIn) {
            tokenBody.setText(authToken);
            tokenBody.setTextColor(Color.WHITE);
        } else {
            tokenBody.setText("⚠️ auth_token পাওয়া যায়নি। আগে এই অ্যাপেই X-এ লগইন করো, অথবা নিচে কুকি পেস্ট করে ইম্পোর্ট করো।");
            tokenBody.setTextColor(Color.parseColor("#FFC107"));
        }
        tokenBox.addView(tokenBody);
        tokenBox.addView(actionButton("COPY TOKEN", ORANGE, () -> {
            if (loggedIn) {
                copy(authToken);
                toast("Token copied");
            } else {
                toast("Token নেই, আগে লগইন করো");
            }
        }));
        box.addView(tokenBox);
        box.addView(gap(14));

        // ---- full cookie section ----
        LinearLayout cookieBox = sectionFrame(BLUE);
        TextView cookieTitle = new TextView(this);
        cookieTitle.setText("🌐 FULL CLEAN COOKIES");
        cookieTitle.setTextColor(BLUE);
        cookieTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cookieTitle.setTextSize(13);
        cookieBox.addView(cookieTitle);

        TextView cookieBody = new TextView(this);
        cookieBody.setTextIsSelectable(true);
        cookieBody.setTextSize(12);
        cookieBody.setTypeface(Typeface.MONOSPACE);
        cookieBody.setPadding(0, dp(10), 0, dp(4));
        cookieBody.setText(cookie == null || cookie.isEmpty() ? "কোনো কুকি পাওয়া যায়নি" : cookie);
        cookieBody.setTextColor(Color.parseColor("#B0BEC5"));
        cookieBox.addView(cookieBody);
        cookieBox.addView(actionButton("COPY FULL COOKIES", BLUE, () -> {
            copy(cookie == null ? "" : cookie);
            toast("Cookies copied");
        }));
        box.addView(cookieBox);
        box.addView(gap(18));

        // ---- import section ----
        TextView importTitle = new TextView(this);
        importTitle.setText("⬇️ অন্য ব্রাউজার/অ্যাপ থেকে কপি করা কুকি এখানে বসাও");
        importTitle.setTextColor(Color.parseColor("#9AA4B2"));
        importTitle.setTextSize(13);
        importTitle.setPadding(0, 0, 0, dp(8));
        box.addView(importTitle);

        final EditText input = new EditText(this);
        input.setHint("auth_token=...; ct0=...");
        input.setHintTextColor(Color.parseColor("#78848F"));
        input.setTextColor(Color.WHITE);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#1E2732"));
        inputBg.setCornerRadius(dp(10));
        inputBg.setStroke(dp(1), Color.parseColor("#2F3B47"));
        input.setBackground(inputBg);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(gap(10));
        box.addView(actionButton("IMPORT & RELOAD", GREEN,
                () -> importCookies(input.getText().toString())));

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setView(scroll)
                .setNegativeButton("Close", null)
                .create();
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
    }

    private void importCookies(String raw) {
        CookieManager cm = CookieManager.getInstance();
        int n = 0;
        for (String part : raw.split("[;\\n]")) {
            part = part.trim();
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String kv = part.substring(0, eq).trim() + "=" + part.substring(eq + 1).trim();
            String attrs = "; Domain=.x.com; Path=/; Secure; HttpOnly";
            cm.setCookie("https://x.com", kv + attrs);
            n++;
        }
        cm.flush();
        toast(n + " cookies set");
        web.loadUrl("https://x.com/home");
    }

    // ---------------------------------------------------------------- 2FA code generator

    private void showTotpDialog() {
        final SharedPreferences sp = getSharedPreferences("xtool", MODE_PRIVATE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);

        final EditText secret = new EditText(this);
        secret.setHint("2FA secret key (Base32)");
        secret.setSingleLine(true);
        secret.setText(sp.getString("totp", ""));
        box.addView(secret);

        final TextView code = new TextView(this);
        code.setTextSize(34);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        code.setGravity(Gravity.CENTER);
        code.setPadding(0, dp(16), 0, dp(4));
        box.addView(code);

        final TextView timer = new TextView(this);
        timer.setGravity(Gravity.CENTER);
        box.addView(timer);

        final String[] current = new String[]{""};
        final Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            String sec = secret.getText().toString().trim();
            if (sec.isEmpty()) {
                current[0] = "";
                code.setText("------");
                timer.setText("");
            } else {
                try {
                    String c = Totp.code(sec);
                    current[0] = c;
                    code.setText(c.substring(0, 3) + " " + c.substring(3));
                    timer.setText(Totp.secondsLeft() + "s");
                } catch (Exception e) {
                    current[0] = "";
                    code.setText("Invalid key");
                    timer.setText("");
                }
            }
            ui.postDelayed(tick[0], 1000);
        };

        TextView hint = new TextView(this);
        hint.setText("এটা X-এর 2FA সেটিংস চালু করার বোতাম নয়। আগে X সেটিংসে (Settings → Security → Two-factor authentication) গিয়ে \"Authentication app\" চালু করো, ওরা যে গোপন কী (Base32 key) দেখাবে সেটা উপরে বসাও। তাহলে এখানেই প্রতি ৩০ সেকেন্ডে নতুন কোড দেখাবে।");
        hint.setTextSize(12);
        hint.setTextColor(Color.parseColor("#78848F"));
        hint.setPadding(0, dp(4), 0, dp(10));
        box.addView(hint, 1);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("2FA Code")
                .setView(box)
                .setPositiveButton("Copy", (d, w) -> {
                    if (!current[0].isEmpty()) {
                        copy(current[0]);
                        sp.edit().putString("totp", secret.getText().toString().trim()).apply();
                        toast("Copied (key saved on this phone)");
                    }
                })
                .setNegativeButton("Close", null)
                .create();
        dlg.setOnDismissListener(d -> ui.removeCallbacks(tick[0]));
        dlg.show();
        tick[0].run();
    }

    // ---------------------------------------------------------------- Clear everything

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Clear cookies & data?")
                .setMessage("You will be logged out of all accounts in this app.")
                .setPositiveButton("Clear", (d, w) -> clearAll())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void clearAll() {
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
        WebStorage.getInstance().deleteAllData();
        web.clearCache(true);
        web.clearHistory();
        toast("Cookies & data cleared");
        web.loadUrl(HOME);
    }

    // ---------------------------------------------------------------- helpers

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("xtool", text));
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
