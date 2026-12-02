package com.lonelylabs.lonelyexe;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** O app: o site Lonely.exe inteiro dentro do Android, com abertura, downloads, arquivos e tela sem conexão. */
public class Principal extends Activity {
    /** Endereço do seu site. Se mudar o repositório, troque só esta linha (e o host/pathPrefix no AndroidManifest.xml). */
    static final String SITE = "https://lonely-labs.github.io/LONELY.exe/";
    private static final String HOST = "lonely-labs.github.io";
    private static final String RAIZ = "/lonely.exe";
    private static final int PEDIR_ARQUIVO = 7001;
    private static final int FUNDO_ESCURO = 0xFF07030F;

    private final Handler tela = new Handler(Looper.getMainLooper());
    private FrameLayout raiz, conteudo;
    private WebView web;
    private Abertura abertura;
    private SemRede semRede;
    private TextView faixa;
    private ValueCallback<Uri[]> escolha;
    private ConnectivityManager.NetworkCallback rede;
    private String senha, script, destinoAtual = SITE;
    private boolean erroNaPagina;
    private long ultimoVoltar;

    @Override
    protected void onCreate(Bundle salvo) {
        super.onCreate(salvo);
        byte[] sorteio = new byte[16];
        new SecureRandom().nextBytes(sorteio);
        StringBuilder sb = new StringBuilder();
        for (byte b : sorteio) sb.append(String.format(Locale.ROOT, "%02x", b & 255));
        senha = sb.toString();

        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(FUNDO_ESCURO);
        conteudo = new FrameLayout(this);
        // as barras do Android e o teclado empurram o site, em qualquer versão do Android
        conteudo.setOnApplyWindowInsetsListener((v, ins) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(ins.getSystemWindowInsetLeft(), ins.getSystemWindowInsetTop(), ins.getSystemWindowInsetRight(), ins.getSystemWindowInsetBottom());
            return ins.consumeSystemWindowInsets();
        });
        raiz.addView(conteudo, new FrameLayout.LayoutParams(-1, -1));

        faixa = Ui.texto(this, "", 14, Ui.TEXTO, true);
        faixa.setGravity(Gravity.CENTER);
        faixa.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 10));
        faixa.setBackground(Ui.caixa(this, Ui.PAINEL, Ui.LILAS, 26));
        faixa.setVisibility(View.GONE);

        abertura = new Abertura(this);
        semRede = new SemRede(this, this::tentarDeNovo, () -> abrirFora(Uri.parse(destinoAtual)));
        setContentView(raiz);
        barras(FUNDO_ESCURO);

        try {
            web = new WebView(this);
        } catch (RuntimeException e) {
            web = null; // aparelho sem o "Android System WebView" ativo
        }
        if (web == null) {
            raiz.addView(semRede, new FrameLayout.LayoutParams(-1, -1));
            semRede.mostrar("Este aparelho não conseguiu abrir o navegador interno do Android. Ative ou atualize o \"Android System WebView\" na Play Store, ou abra o site no navegador.", false);
            return;
        }

        configurar();
        conteudo.addView(web, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams pf = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pf.bottomMargin = Ui.dp(this, 96);
        conteudo.addView(faixa, pf);
        raiz.addView(semRede, new FrameLayout.LayoutParams(-1, -1));
        raiz.addView(abertura, new FrameLayout.LayoutParams(-1, -1));
        vigiarRede();

        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null && ehDoSite(in.getData())) {
            destinoAtual = in.getDataString();
        }
        boolean voltou = false;
        if (salvo != null) {
            try {
                voltou = web.restoreState(salvo) != null;
            } catch (RuntimeException e) {
                voltou = false;
            }
        }
        if (!voltou) web.loadUrl(destinoAtual);
        // se a página travar, a abertura sai mesmo assim depois de um tempo
        tela.postDelayed(() -> abertura.esconder(), 15000);
    }

    private void configurar() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setGeolocationEnabled(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setCacheMode(temRede() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);
        s.setUserAgentString(s.getUserAgentString() + " LonelyApp/" + versao());
        web.setBackgroundColor(FUNDO_ESCURO);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.addJavascriptInterface(new Ponte(this, senha), "LonelyApp");
        web.setWebViewClient(new Cliente());
        web.setWebChromeClient(new Navegador());
        web.setDownloadListener((url, agente, disposicao, tipo, tamanho) -> baixar(url, agente, disposicao, tipo));
    }

    private String versao() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "2" : v;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return "2";
        }
    }

    /* ---------- navegação ---------- */

    private final class Cliente extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            if (!r.isForMainFrame()) return false;
            return desviar(r.getUrl());
        }

        @Override
        public void onPageStarted(WebView v, String url, Bitmap icone) {
            erroNaPagina = false;
            if (url != null && ehDoSite(Uri.parse(url))) destinoAtual = url;
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            CookieManager.getInstance().flush();
            if (erroNaPagina) {
                semRede.mostrar(temRede()
                        ? "Não consegui abrir o Lonely.exe agora. Tente de novo em instantes."
                        : "Você está sem internet. Assim que ela voltar, o Lonely.exe abre sozinho.", true);
                abertura.esconder();
                return;
            }
            semRede.esconder();
            injetar();
            tela.postDelayed(() -> abertura.esconder(), 250);
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
            if (r.isForMainFrame()) erroNaPagina = true;
        }

        @Override
        public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) {
            if (r.isForMainFrame() && e.getStatusCode() >= 400) erroNaPagina = true;
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            // o processo do navegador interno caiu (pouca memória): reabre o app em vez de fechar
            tela.post(() -> {
                aviso("O Lonely.exe precisou reiniciar a página.");
                Intent i = new Intent(Principal.this, Principal.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                finish();
                startActivity(i);
            });
            return true;
        }
    }

    private final class Navegador extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (escolha != null) escolha.onReceiveValue(null);
            escolha = cb;
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            // só filtra quando o site pede tipos puros (image/*, video/*); extensões como .exe e .zip liberam todos os arquivos
            String[] aceita = p.getAcceptTypes();
            List<String> tipos = new ArrayList<>();
            boolean soTipos = aceita != null && aceita.length > 0;
            if (aceita != null) {
                for (String a : aceita) {
                    String t = a == null ? "" : a.trim();
                    if (t.contains("/")) tipos.add(t);
                    else if (!t.isEmpty()) soTipos = false;
                }
            }
            if (soTipos && !tipos.isEmpty()) i.putExtra(Intent.EXTRA_MIME_TYPES, tipos.toArray(new String[0]));
            try {
                startActivityForResult(i, PEDIR_ARQUIVO);
            } catch (ActivityNotFoundException e) {
                escolha = null;
                cb.onReceiveValue(null);
                aviso("Não achei nenhum aplicativo para escolher arquivos.");
            }
            return true;
        }
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        super.onActivityResult(pedido, resultado, dados);
        if (pedido != PEDIR_ARQUIVO || escolha == null) return;
        Uri[] r = resultado == RESULT_OK && dados != null ? WebChromeClient.FileChooserParams.parseResult(resultado, dados) : null;
        escolha.onReceiveValue(r);
        escolha = null;
    }

    private boolean desviar(Uri u) {
        String esq = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        if (esq.equals("about") || esq.equals("blob") || esq.equals("data") || esq.equals("javascript")) return false;
        if (ehDoSite(u)) return false;
        abrirFora(u);
        return true;
    }

    private static boolean ehDoSite(Uri u) {
        String caminho = u.getPath() == null ? "" : u.getPath().toLowerCase(Locale.ROOT);
        return "https".equalsIgnoreCase(u.getScheme()) && HOST.equalsIgnoreCase(u.getHost())
                && (caminho.equals(RAIZ) || caminho.startsWith(RAIZ + "/"));
    }

    /** Links de fora (Drive, MediaFire, itch.io, e-mail...) abrem no navegador ou no app certo. */
    private void abrirFora(Uri u) {
        String esq = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        if (!(esq.equals("http") || esq.equals("https") || esq.equals("mailto") || esq.equals("tel") || esq.equals("sms") || esq.equals("market"))) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (ActivityNotFoundException | SecurityException e) {
            aviso("Nenhum aplicativo consegue abrir este link.");
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (web != null && i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null && ehDoSite(i.getData())) {
            destinoAtual = i.getDataString();
            web.loadUrl(destinoAtual);
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && semRede.getVisibility() != View.VISIBLE && web.canGoBack()) {
            web.goBack();
            return;
        }
        long agora = SystemClock.uptimeMillis();
        if (agora - ultimoVoltar < 2000) {
            super.onBackPressed();
            return;
        }
        ultimoVoltar = agora;
        aviso("Toque de novo em voltar para sair");
    }

    /* ---------- downloads ---------- */

    private void baixar(String url, String agente, String disposicao, String tipo) {
        if (url == null) return;
        String nome = URLUtil.guessFileName(url, disposicao, tipo);
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            // o script do site cuida de salvar em pedaços; isto é só o plano B
            web.evaluateJavascript("window.__lonelySalvar&&window.__lonelySalvar(" + JSONObject.quote(url) + "," + JSONObject.quote(nome) + "," + JSONObject.quote(tipo == null ? "" : tipo) + ")", null);
            return;
        }
        Uri uri = Uri.parse(url);
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            abrirFora(uri);
            return;
        }
        try {
            DownloadManager.Request p = new DownloadManager.Request(uri);
            p.setTitle(nome);
            p.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) p.addRequestHeader("Cookie", cookie);
            if (agente != null) p.addRequestHeader("User-Agent", agente);
            if (Build.VERSION.SDK_INT >= 29) p.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, nome);
            else p.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, nome);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(p);
            aviso("Baixando " + nome + ". Acompanhe na notificação.");
        } catch (RuntimeException e) {
            abrirFora(uri);
        }
    }

    /* ---------- peças usadas pela Ponte ---------- */

    void mudarFundo(int cor) {
        runOnUiThread(() -> barras(cor));
    }

    void compartilhar(String titulo, String texto) {
        runOnUiThread(() -> {
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto);
            if (!titulo.isEmpty()) i.putExtra(Intent.EXTRA_SUBJECT, titulo);
            try {
                startActivity(Intent.createChooser(i, "Compartilhar"));
            } catch (ActivityNotFoundException e) {
                aviso("Nenhum aplicativo para compartilhar.");
            }
        });
    }

    void faixa(String t) {
        runOnUiThread(() -> {
            faixa.setText(t);
            faixa.setVisibility(View.VISIBLE);
        });
    }

    void faixaFim() {
        runOnUiThread(() -> faixa.setVisibility(View.GONE));
    }

    void aviso(String t) {
        runOnUiThread(() -> Toast.makeText(this, t, Toast.LENGTH_LONG).show());
    }

    /** Pinta o fundo e as barras do sistema com a cor do tema do site e escolhe ícones claros ou escuros. */
    private void barras(int cor) {
        raiz.setBackgroundColor(cor);
        Window w = getWindow();
        boolean claro = Color.luminance(cor) > 0.5f;
        w.setStatusBarColor(cor);
        w.setNavigationBarColor(cor);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(claro ? m : 0, m);
            }
        } else {
            View d = w.getDecorView();
            int f = d.getSystemUiVisibility();
            int m = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
            d.setSystemUiVisibility(claro ? (f | m) : (f & ~m));
        }
    }

    /* ---------- script do site e rede ---------- */

    private void injetar() {
        if (web == null) return;
        if (script == null) script = lerScript();
        web.evaluateJavascript(script, null);
    }

    private String lerScript() {
        try (InputStream in = getResources().openRawResource(R.raw.ponte)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8).replace("%SENHA%", senha);
        } catch (IOException e) {
            return "";
        }
    }

    private boolean temRede() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (RuntimeException e) {
            return true;
        }
    }

    private void vigiarRede() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            rede = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network n) {
                    tela.post(() -> redeVoltou());
                }
            };
            cm.registerDefaultNetworkCallback(rede);
        } catch (RuntimeException e) {
            rede = null;
        }
    }

    private void redeVoltou() {
        if (web == null) return;
        web.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);
        if (erroNaPagina) tentarDeNovo();
    }

    private void tentarDeNovo() {
        if (web == null) return;
        erroNaPagina = false;
        semRede.esconder();
        abertura.mostrar();
        web.getSettings().setCacheMode(temRede() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);
        web.loadUrl(destinoAtual);
        tela.postDelayed(() -> abertura.esconder(), 15000);
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        if (web != null) {
            try {
                web.saveState(b);
            } catch (RuntimeException e) {
                // sem estado para guardar: o app abre no início
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (rede != null) {
            try {
                ((ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback(rede);
            } catch (RuntimeException e) {
                // já estava solto
            }
        }
        if (escolha != null) {
            escolha.onReceiveValue(null);
            escolha = null;
        }
        if (web != null) {
            conteudo.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }
}
