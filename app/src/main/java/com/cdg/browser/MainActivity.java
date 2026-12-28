package com.cdg.browser;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout root, toolbar, bottom;
    private EditText address;
    private FrameLayout pageHost;
    private final ArrayList<WebView> tabs = new ArrayList<>();
    private final ArrayList<String> history = new ArrayList<>();
    private int active = 0;
    private boolean dark = false;
    private boolean privateMode = false;
    private final int navy = Color.rgb(16,27,42);
    private final int blue = Color.rgb(49,93,155);
    private android.content.SharedPreferences prefs;
    private View fullscreenVideoView;
    private FrameLayout fullscreenContainer;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private int savedSystemUiVisibility;
    private SeekBar videoSeekBar;
    private TextView videoPlayButton;
    private final Handler videoUiHandler = new Handler(Looper.getMainLooper());
    private final Runnable videoUiUpdater = new Runnable() {
        @Override public void run() {
            WebView w = current();
            if (fullscreenVideoView == null || w == null || videoSeekBar == null) return;
            w.evaluateJavascript("(function(){var v=document.querySelector('video');return v?JSON.stringify({t:v.currentTime||0,d:v.duration||0,p:!v.paused}):'{}';})()", value -> {
                try {
                    String raw = value == null ? "{}" : value;
                    Object decoded = new org.json.JSONTokener(raw).nextValue();
                    if (decoded instanceof String) raw = (String) decoded;
                    org.json.JSONObject data = new org.json.JSONObject(raw);
                    double duration = data.optDouble("d", 0), time = data.optDouble("t", 0);
                    videoSeekBar.setMax((int)Math.max(1, duration));
                    videoSeekBar.setProgress((int)Math.min(duration, time));
                    videoPlayButton.setText(data.optBoolean("p", false) ? "Ⅱ" : "▶");
                } catch (Exception ignored) { }
            });
            videoUiHandler.postDelayed(this, 700);
        }
    };

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("cdg", MODE_PRIVATE);
        buildShell();
        newTab("https://www.google.com");
    }

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private TextView button(String label, int size) {
        TextView v = new TextView(this); v.setText(label); v.setTextSize(size);
        v.setTextColor(dark ? Color.WHITE : navy); v.setGravity(Gravity.CENTER);
        v.setPadding(dp(10), dp(8), dp(10), dp(8)); return v;
    }
    private void buildShell() {
        // Interface responsiva: barras do Android visíveis e área da página
        // redimensionada quando o teclado aparece.
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);

        final int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        final boolean compactPhone = screenWidthDp < 360;
        final int brandHeight = compactPhone ? 44 : 48;
        final int addressBarHeight = compactPhone ? 50 : 54;
        final int bottomHeight = compactPhone ? 46 : 50;
        final int logoSize = compactPhone ? 32 : 36;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(dark ? navy : Color.WHITE);

        // Cabeçalho da marca + botão de abas.
        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.setPadding(dp(10), dp(3), dp(8), dp(3));
        brandRow.setBackgroundColor(dark ? navy : Color.rgb(246,248,251));
        ImageView logo = new ImageView(this);
        try { logo.setImageDrawable(getResources().getDrawable(com.cdg.browser.R.drawable.cdg_logo)); }
        catch (Exception ignored) { logo.setImageResource(android.R.drawable.ic_menu_view); }
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(logoSize), dp(logoSize)));
        TextView brand = button("CDG Browser", compactPhone ? 15 : 16);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        brandRow.addView(brand, new LinearLayout.LayoutParams(0, dp(brandHeight), 1));
        TextView tabsButton = button("▢ " + tabs.size(), 16);
        tabsButton.setContentDescription("Ver guias abertas");
        tabsButton.setOnClickListener(v -> showTabs());
        brandRow.addView(tabsButton, new LinearLayout.LayoutParams(dp(compactPhone ? 58 : 66), dp(brandHeight)));
        root.addView(brandRow, new LinearLayout.LayoutParams(-1, dp(brandHeight)));

        // Barra de endereço em linha própria, com espaço suficiente para tocar e digitar.
        toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(6), dp(3), dp(6), dp(3));
        toolbar.setBackgroundColor(dark ? navy : Color.rgb(246,248,251));
        TextView home = button("⌂", 22);
        home.setOnClickListener(v -> showHome());
        toolbar.addView(home, new LinearLayout.LayoutParams(dp(compactPhone ? 38 : 42), dp(addressBarHeight)));

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(compactPhone ? 13 : 14);
        address.setHint("Pesquisar ou digitar endereço");
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setSelectAllOnFocus(false);
        address.setFocusable(true);
        address.setFocusableInTouchMode(true);
        address.setMinHeight(dp(addressBarHeight));
        address.setGravity(Gravity.CENTER_VERTICAL);
        address.setPadding(dp(10), 0, dp(8), 0);
        address.setBackgroundColor(dark ? Color.rgb(39,52,69) : Color.WHITE);
        address.setTextColor(dark ? Color.WHITE : navy);
        address.setHintTextColor(Color.GRAY);
        toolbar.addView(address, new LinearLayout.LayoutParams(0, dp(addressBarHeight), 1));
        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                navigate(address.getText().toString());
                ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(), 0);
                address.clearFocus();
                return true;
            }
            return false;
        });
        TextView menu = button("⋮", 24);
        menu.setOnClickListener(v -> showMenu(menu));
        toolbar.addView(menu, new LinearLayout.LayoutParams(dp(compactPhone ? 38 : 42), dp(addressBarHeight)));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(addressBarHeight)));

        pageHost = new FrameLayout(this);
        root.addView(pageHost, new LinearLayout.LayoutParams(-1, 0, 1));

        bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setBackgroundColor(dark ? navy : Color.rgb(246,248,251));
        addBottom("‹", () -> goBack(), bottomHeight);
        addBottom("›", () -> goForward(), bottomHeight);
        addBottom("+", () -> newTab("https://www.google.com"), bottomHeight);
        addBottom("▢", () -> showTabs(), bottomHeight);
        addBottom("☰", () -> showMenu(bottom), bottomHeight);
        root.addView(bottom, new LinearLayout.LayoutParams(-1, dp(bottomHeight)));

        // Android 15+ draws apps edge-to-edge by default (targetSdk 35).
        // Reserve the system navigation-bar area so Android's Back/Home/Recents
        // buttons never cover the browser's bottom toolbar.
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int navBottom;
            if (Build.VERSION.SDK_INT >= 30) {
                navBottom = insets.getInsets(
                    WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout()
                ).bottom;
            } else {
                navBottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(view.getPaddingLeft(), view.getPaddingTop(),
                view.getPaddingRight(), navBottom);
            return insets;
        });

        setContentView(root);
        root.requestApplyInsets();
    }
    private void addBottom(String s, Runnable r, int height) {
        TextView t = button(s, 21);
        t.setMinHeight(dp(height));
        t.setContentDescription("Navegação " + s);
        bottom.addView(t, new LinearLayout.LayoutParams(0, dp(height), 1));
        t.setOnClickListener(v -> r.run());
    }
    private WebView makeWebView() {
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.getSettings().setLoadsImagesAutomatically(true);
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (fullscreenVideoView != null) { callback.onCustomViewHidden(); return; }
                fullscreenVideoView = view;
                fullscreenCallback = callback;
                savedSystemUiVisibility = getWindow().getDecorView().getSystemUiVisibility();
                fullscreenContainer = new FrameLayout(MainActivity.this);
                fullscreenContainer.setBackgroundColor(Color.BLACK);
                fullscreenContainer.addView(view, new FrameLayout.LayoutParams(-1, -1));

                // Barra própria do CDG para sair da tela cheia sem depender dos controles do site.
                TextView close = new TextView(MainActivity.this);
                close.setText("✕");
                close.setTextColor(Color.WHITE);
                close.setTextSize(22);
                close.setGravity(Gravity.CENTER);
                close.setBackgroundColor(0x99000000);
                FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.END);
                fullscreenContainer.addView(close, closeParams);
                close.setOnClickListener(v -> hideFullscreenVideo());

                LinearLayout controls = new LinearLayout(MainActivity.this);
                controls.setGravity(Gravity.CENTER_VERTICAL);
                controls.setPadding(dp(12), dp(8), dp(12), dp(8));
                controls.setBackgroundColor(0xAA101B2A);
                FrameLayout.LayoutParams controlsParams = new FrameLayout.LayoutParams(-1, dp(60), Gravity.BOTTOM);
                videoPlayButton = new TextView(MainActivity.this);
                videoPlayButton.setText("▶"); videoPlayButton.setTextColor(Color.WHITE);
                videoPlayButton.setTextSize(22); videoPlayButton.setGravity(Gravity.CENTER);
                controls.addView(videoPlayButton, new LinearLayout.LayoutParams(dp(48), -1));
                videoPlayButton.setOnClickListener(v -> runVideoScript("var x=document.querySelector('video');if(x){if(x.paused)x.play();else x.pause();}"));
                videoSeekBar = new SeekBar(MainActivity.this);
                controls.addView(videoSeekBar, new LinearLayout.LayoutParams(0, -1, 1));
                videoSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    public void onStartTrackingTouch(SeekBar bar) { videoUiHandler.removeCallbacks(videoUiUpdater); }
                    public void onStopTrackingTouch(SeekBar bar) { runVideoScript("var x=document.querySelector('video');if(x)x.currentTime=" + bar.getProgress() + ";"); videoUiHandler.post(videoUiUpdater); }
                    public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { }
                });
                TextView mute = new TextView(MainActivity.this);
                mute.setText("♫"); mute.setTextColor(Color.WHITE); mute.setTextSize(22); mute.setGravity(Gravity.CENTER);
                controls.addView(mute, new LinearLayout.LayoutParams(dp(48), -1));
                mute.setOnClickListener(v -> runVideoScript("var x=document.querySelector('video');if(x)x.muted=!x.muted;"));
                fullscreenContainer.addView(controls, controlsParams);

                addContentView(fullscreenContainer, new ViewGroup.LayoutParams(-1, -1));
                videoUiHandler.post(videoUiUpdater);
                // Não ocultar barras do sistema nem destruir a navegação do navegador.
                // O vídeo fica em uma camada temporária; o botão X e o botão Voltar saem dela.
            }
            @Override public void onHideCustomView() { hideFullscreenVideo(); }
            @Override public void onProgressChanged(WebView view, int progress) {
                if (view == current() && address != null && progress == 100) address.setText(view.getUrl());
            }
        });
        w.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){ if(view==current()){address.setText(url);} }
            @Override public void onPageFinished(WebView view,String url){ if(view==current()){address.setText(url); if(!privateMode && url.startsWith("http")){history.add(0,url); if(history.size()>100)history.remove(history.size()-1);}}}
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req){return false;}
        });
        w.setDownloadListener((url,ua,disp,mime,len)->{
            DownloadManager.Request req=new DownloadManager.Request(Uri.parse(url));
            req.addRequestHeader("User-Agent",ua); req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            String name=URLUtil.guessFileName(url,disp,mime); req.setTitle(name);
            ((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(req);
            Toast.makeText(this,"Download iniciado",Toast.LENGTH_SHORT).show();
        });
        return w;
    }
    private WebView current(){ return tabs.isEmpty()?null:tabs.get(active); }
    private void newTab(String url){
        WebView w=makeWebView(); tabs.add(w); active=tabs.size()-1;
        pageHost.removeAllViews(); pageHost.addView(w,new FrameLayout.LayoutParams(-1,-1));
        if(url!=null)w.loadUrl(url);
        refreshTabCounter();
    }
    private void refreshTabCounter() {
        if (root == null || root.getChildCount() == 0) return;
        View top = root.getChildAt(0);
        if (top instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) top;
            if (row.getChildCount() >= 3 && row.getChildAt(2) instanceof TextView)
                ((TextView) row.getChildAt(2)).setText("▢ " + tabs.size());
        }
    }

    private void navigate(String raw){
        String s=raw.trim(); if(s.isEmpty())return;
        if(!s.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            if(s.contains(".")&&!s.contains(" ")) s="https://"+s;
            else s="https://www.google.com/search?q="+Uri.encode(s);
        }
        current().loadUrl(s);
    }
    private void showHome(){
        address.setText("");
        String html="<html><meta name='viewport' content='width=device-width, initial-scale=1'><body style='font-family:sans-serif;background:"+(dark?"#101b2a":"#ffffff")+";color:"+(dark?"white":"#172334")+";padding:28px'><h1 style='margin-top:70px'>CDG Browser</h1><p>Seu navegador. Sua internet.</p><div style='display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-top:32px'>"+tile("Google","https://www.google.com")+tile("YouTube","https://m.youtube.com")+tile("Wikipedia","https://pt.wikipedia.org")+tile("DuckDuckGo","https://duckduckgo.com")+"</div><p style='margin-top:40px;color:gray'>Sem conta Samsung. Sem sincronização Samsung.</p></body></html>";
        current().loadDataWithBaseURL(null,html,"text/html","UTF-8",null);
    }
    private String tile(String name,String url){return "<a href='"+url+"' style='padding:22px;border-radius:16px;background:"+(dark?"#26384d":"#f1f4f8")+";color:"+(dark?"white":"#172334")+";text-decoration:none;text-align:center'>"+name+"</a>";}
    private void goBack(){if(current()!=null&&current().canGoBack())current().goBack();}
    private void goForward(){if(current()!=null&&current().canGoForward())current().goForward();}
    private void showTabs(){
        String[] names=new String[tabs.size()]; for(int i=0;i<tabs.size();i++) names[i]="Aba "+(i+1)+(tabs.get(i).getUrl()==null?"":" — "+tabs.get(i).getUrl());
        new AlertDialog.Builder(this).setTitle("Abas abertas").setItems(names,(d,which)->{active=which;pageHost.removeAllViews();pageHost.addView(current(),new FrameLayout.LayoutParams(-1,-1));address.setText(current().getUrl());})
        .setPositiveButton("Nova aba",(d,w)->newTab("https://www.google.com")).setNegativeButton("Fechar aba atual",(d,w)->{if(tabs.size()>1){pageHost.removeView(current());current().destroy();tabs.remove(active);active=Math.max(0,active-1);pageHost.removeAllViews();pageHost.addView(current(),new FrameLayout.LayoutParams(-1,-1));refreshTabCounter();}}).show();
    }
    private void showMenu(View anchor){
        String[] items={"Favoritar página","Favoritos","Histórico","Downloads","Não registrar histórico","Tema claro/escuro","Recarregar"};
        new AlertDialog.Builder(this).setTitle("CDG Browser").setItems(items,(d,n)->{
            switch(n){
                case 0: if(current().getUrl()!=null){prefs.edit().putString("fav_"+prefs.getInt("fav_count",0),current().getUrl()).putInt("fav_count",prefs.getInt("fav_count",0)+1).apply();Toast.makeText(this,"Adicionado aos favoritos",0).show();} break;
                case 1: showSaved("Favoritos","fav_"); break;
                case 2: showHistory(); break;
                case 3: startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); break;
                case 4: privateMode=!privateMode; Toast.makeText(this,privateMode?"Registro do histórico pausado":"Registro do histórico ativado",0).show(); break;
                case 5: dark=!dark; if(current()!=null && current().getParent() instanceof android.view.ViewGroup){((android.view.ViewGroup)current().getParent()).removeView(current());} buildShell(); pageHost.addView(current(),new FrameLayout.LayoutParams(-1,-1)); break;
                case 6: current().reload(); break;
            }
        }).show();
    }
    private void showSaved(String title,String prefix){
        int count=prefs.getInt("fav_count",0); ArrayList<String> vals=new ArrayList<>();
        for(int i=0;i<count;i++){String x=prefs.getString(prefix+i,null);if(x!=null)vals.add(x);}
        if(vals.isEmpty()){Toast.makeText(this,"Ainda não há favoritos",0).show();return;}
        new AlertDialog.Builder(this).setTitle(title).setItems(vals.toArray(new String[0]),(d,n)->current().loadUrl(vals.get(n))).show();
    }
    private void showHistory(){
        if(history.isEmpty()){Toast.makeText(this,"Histórico vazio nesta sessão",0).show();return;}
        new AlertDialog.Builder(this).setTitle("Histórico").setItems(history.toArray(new String[0]),(d,n)->current().loadUrl(history.get(n))).show();
    }
    private void runVideoScript(String script) {
        WebView w = current();
        if (w != null) w.evaluateJavascript("(function(){" + script + "})()", null);
    }
    private void hideFullscreenVideo() {
        if (fullscreenVideoView == null) return;
        videoUiHandler.removeCallbacks(videoUiUpdater);
        videoSeekBar = null;
        videoPlayButton = null;
        if (fullscreenContainer != null) {
            ViewGroup parent = (ViewGroup) fullscreenContainer.getParent();
            if (parent != null) parent.removeView(fullscreenContainer);
        }
        fullscreenVideoView = null;
        fullscreenContainer = null;
        root.setVisibility(View.VISIBLE);
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        if (fullscreenCallback != null) {
            fullscreenCallback.onCustomViewHidden();
            fullscreenCallback = null;
        }
    }
    @Override public void onBackPressed(){
        if (fullscreenVideoView != null) { hideFullscreenVideo(); return; }
        if(current()!=null&&current().canGoBack())current().goBack();else super.onBackPressed();
    }
    @Override protected void onDestroy(){for(WebView w:tabs)w.destroy();super.onDestroy();}
}
