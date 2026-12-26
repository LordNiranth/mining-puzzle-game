package com.lordniranth.miningpuzzle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

/** Shows the web game full screen, from files on the device, and keeps those files up to date. */
public final class MainActivity extends Activity {
    /** Saves belong to this address. Changing it would lose every player's progress. */
    private static final String HOST = "appassets.androidplatform.net";
    private static final String FOLDER = "/game/";
    private static final String HOME = "https://" + HOST + FOLDER + "index.html";

    private static final String REPO = "LordNiranth/mining-puzzle-game";
    private static final String SOURCE = "https://raw.githubusercontent.com/" + REPO + "/main/game/";
    private static final String NEW_APP = "https://github.com/" + REPO + "/releases/latest/download/mining-puzzle.apk";

    private static final long CHECK_EVERY = 10 * 60 * 1000;
    /** A short trip to another app, such as to fetch a save code, must not reload the game. */
    private static final long AWAY = 10 * 60 * 1000;

    private FrameLayout frame;
    private WebView web;
    private Updater updater;
    private volatile int version;
    private long checked = -CHECK_EVERY;
    private long left = -1;
    private boolean asked;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            updater = new Updater(new File(getFilesDir(), "game"), new Updater.Bundled() {
                @Override
                public InputStream open(String path) throws IOException {
                    return getAssets().open("game/" + path);
                }
            }, SOURCE);
        } catch (IOException e) {
            throw new IllegalStateException("the game is missing from the app", e);
        }
        version = updater.newest();
        updater.tidy(version);

        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        frame.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets i = in.getInsets(WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                    v.setPadding(i.left, i.top, i.right, i.bottom);
                    return WindowInsets.CONSUMED;
                }
                return v.onApplyWindowInsets(in);
            }
        });
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        setContentView(frame);
        show();
    }

    private void show() {
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Clip(), "AppClip");
        web.setWebViewClient(new Client());
        frame.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.loadUrl(HOME);
    }

    @Override
    protected void onStart() {
        super.onStart();
        long now = SystemClock.elapsedRealtime();
        if (left >= 0 && now - left > AWAY) {
            int next = updater.newest();
            if (next > version) {
                version = next;
                web.loadUrl(HOME);
            }
        }
        if (now - checked >= CHECK_EVERY) {
            checked = now;
            new Thread("update") {
                @Override
                public void run() {
                    lookForUpdate();
                }
            }.start();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        left = SystemClock.elapsedRealtime();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        frame.removeAllViews();
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) fullScreen();
    }

    private void fullScreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    private void lookForUpdate() {
        try {
            final Updater.Listing l = updater.check();
            Log.i("MiningPuzzle", "game " + version + " in use, newest " + updater.newest());
            if (l.app > getPackageManager().getPackageInfo(getPackageName(), 0).versionCode) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        offerNewApp();
                    }
                });
            }
        } catch (Exception e) {
            // Offline, or the update did not arrive whole: play on, and try again later.
            Log.i("MiningPuzzle", "no update: " + e.getMessage());
        }
    }

    /** Only for changes to the app itself. Changes to the game arrive without this. */
    private void offerNewApp() {
        if (asked || isFinishing() || isDestroyed()) return;
        asked = true;
        new AlertDialog.Builder(this)
                .setMessage("There is a new version of the app. Install it over this one and your progress stays.")
                .setPositiveButton("Download", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        browse(Uri.parse(NEW_APP));
                    }
                })
                .setNegativeButton("Later", null)
                .show();
    }

    private void browse(Uri address) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, address));
        } catch (ActivityNotFoundException e) {
            Log.i("MiningPuzzle", "no browser");
        }
    }

    /** Lets the game's "Copy code" button reach the clipboard, which a WebView may refuse. */
    private final class Clip {
        @JavascriptInterface
        public void copy(final String text) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    ClipboardManager c = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    c.setPrimaryClip(ClipData.newPlainText("Save code", text));
                }
            });
        }
    }

    private final class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            try {
                if ("fonts.googleapis.com".equals(u.getHost())) {
                    String css = "@font-face{font-family:'Jersey 15';src:url(https://" + HOST + "/Jersey15.ttf)}";
                    return answer("text/css", new ByteArrayInputStream(css.getBytes("UTF-8")));
                }
                if (!HOST.equals(u.getHost())) return null;
                String path = u.getPath();
                if ("/Jersey15.ttf".equals(path)) return answer("font/ttf", getAssets().open("Jersey15.ttf"));
                if (path != null && path.startsWith(FOLDER)) {
                    path = path.substring(FOLDER.length());
                    return answer(type(path), updater.open(version, path));
                }
            } catch (IOException e) {
                Log.w("MiningPuzzle", "missing " + u);
            }
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                    Collections.<String, String>emptyMap(), new ByteArrayInputStream(new byte[0]));
        }

        private WebResourceResponse answer(String type, InputStream body) {
            // Without this, an update could show pictures remembered from the version before.
            return new WebResourceResponse(type, type.startsWith("text/") ? "UTF-8" : null, 200, "OK",
                    Collections.singletonMap("Cache-Control", "no-store"), body);
        }

        private String type(String path) {
            if (path.endsWith(".html")) return "text/html";
            if (path.endsWith(".png")) return "image/png";
            if (path.endsWith(".js")) return "text/javascript";
            if (path.endsWith(".css")) return "text/css";
            return "application/octet-stream";
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (HOST.equals(request.getUrl().getHost())) return false;
            browse(request.getUrl());
            return true;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            view.evaluateJavascript("Object.defineProperty(navigator,'clipboard',{configurable:true,"
                    + "value:{writeText:async t=>AppClip.copy(String(t))}})", null);
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            // Android closed the page to save memory. The game saves every move, so open it again.
            frame.removeAllViews();
            view.destroy();
            show();
            return true;
        }
    }
}
