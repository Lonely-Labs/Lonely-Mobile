package com.lonelylabs.lonelyexe;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ponte entre o site e o Android (window.LonelyApp).
 * Toda chamada exige a senha sorteada a cada abertura do app, que só o script injetado na página principal conhece:
 * assim nenhum anúncio ou vídeo de outro site dentro da página consegue gravar arquivos no aparelho.
 */
final class Ponte {
    private static final class Saida {
        String nome;
        long total, escrito, ultimoAviso;
        OutputStream fluxo;
        Uri uri;
        File arquivo;
    }

    private final Principal ato;
    private final String senha;
    private final Object trava = new Object();
    private final Map<Integer, Saida> abertos = new HashMap<>();
    private int proximo = 1;

    Ponte(Principal ato, String senha) {
        this.ato = ato;
        this.senha = senha;
    }

    private boolean ok(String s) {
        return senha.equals(s);
    }

    @JavascriptInterface
    public void fundo(String s, String cor) {
        if (!ok(s)) return;
        int c = lerCor(cor);
        if (c != 0) ato.mudarFundo(c);
    }

    @JavascriptInterface
    public void compartilhar(String s, String titulo, String texto, String url) {
        if (!ok(s)) return;
        StringBuilder b = new StringBuilder();
        if (!texto.isEmpty()) b.append(texto);
        if (!url.isEmpty()) {
            if (b.length() > 0) b.append('\n');
            b.append(url);
        }
        if (b.length() == 0) b.append(titulo);
        ato.compartilhar(titulo, b.toString());
    }

    @JavascriptInterface
    public int abrir(String s, String nome, String tipo, double tamanho) {
        if (!ok(s)) return 0;
        Saida o = new Saida();
        o.nome = nomeSeguro(nome);
        o.total = (long) tamanho;
        try {
            Context c = ato.getApplicationContext();
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver r = c.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, o.nome);
                v.put(MediaStore.MediaColumns.MIME_TYPE, tipo == null || tipo.isEmpty() ? "application/octet-stream" : tipo);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                o.uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (o.uri == null) throw new IOException("sem destino");
                o.fluxo = r.openOutputStream(o.uri);
            } else {
                // Android 9 ou menor: sem pedir permissão, vai para a pasta do app em Download
                File pasta = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (pasta == null) pasta = c.getFilesDir();
                if (!pasta.exists() && !pasta.mkdirs()) throw new IOException("sem pasta");
                o.arquivo = nomeLivre(pasta, o.nome);
                o.fluxo = new BufferedOutputStream(new FileOutputStream(o.arquivo), 1 << 16);
            }
            if (o.fluxo == null) throw new IOException("sem arquivo");
        } catch (IOException | RuntimeException e) {
            descartar(o);
            ato.aviso("Não consegui criar o arquivo na pasta Download.");
            return 0;
        }
        int id;
        synchronized (trava) {
            id = proximo++;
            abertos.put(id, o);
        }
        ato.faixa("Salvando " + o.nome + "...");
        return id;
    }

    @JavascriptInterface
    public boolean parte(String s, int id, String base64) {
        if (!ok(s)) return false;
        Saida o;
        synchronized (trava) {
            o = abertos.get(id);
        }
        if (o == null) return false;
        try {
            byte[] b = Base64.decode(base64, Base64.DEFAULT);
            o.fluxo.write(b);
            o.escrito += b.length;
            long agora = SystemClock.uptimeMillis();
            if (agora - o.ultimoAviso > 300) {
                o.ultimoAviso = agora;
                String pct = o.total > 0 ? " " + Math.min(100, o.escrito * 100 / o.total) + "%" : "";
                ato.faixa("Salvando " + o.nome + pct);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            synchronized (trava) {
                abertos.remove(id);
            }
            descartar(o);
            ato.faixaFim();
            ato.aviso("Não consegui salvar o arquivo. Veja se há espaço no aparelho.");
            return false;
        }
    }

    @JavascriptInterface
    public void fechar(String s, int id, boolean deuCerto) {
        if (!ok(s)) return;
        Saida o;
        synchronized (trava) {
            o = abertos.remove(id);
        }
        if (o == null) return;
        ato.faixaFim();
        if (!deuCerto) {
            descartar(o);
            ato.aviso("O salvamento foi interrompido.");
            return;
        }
        try {
            o.fluxo.flush();
            o.fluxo.close();
            if (o.uri != null) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                ato.getApplicationContext().getContentResolver().update(o.uri, v, null, null);
                ato.aviso("Pronto! " + o.nome + " está na pasta Download.");
            } else if (o.arquivo != null) {
                ato.aviso("Pronto! Salvo em " + o.arquivo.getAbsolutePath());
            }
        } catch (IOException | RuntimeException e) {
            descartar(o);
            ato.aviso("Não consegui terminar de salvar o arquivo.");
        }
    }

    @JavascriptInterface
    public void erro(String s, String mensagem) {
        if (!ok(s)) return;
        ato.faixaFim();
        ato.aviso("Não consegui salvar o arquivo.");
    }

    private void descartar(Saida o) {
        try {
            if (o.fluxo != null) o.fluxo.close();
        } catch (IOException | RuntimeException e) {
            // já estava fechado
        }
        try {
            if (o.uri != null) ato.getApplicationContext().getContentResolver().delete(o.uri, null, null);
            if (o.arquivo != null && !o.arquivo.delete()) o.arquivo.deleteOnExit();
        } catch (RuntimeException e) {
            // sem o que apagar
        }
    }

    static String nomeSeguro(String nome) {
        String n = nome == null ? "" : nome.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_").trim();
        if (n.length() > 120) n = n.substring(n.length() - 120);
        return n.isEmpty() || n.equals(".") || n.equals("..") ? "jogo.zip" : n;
    }

    private static File nomeLivre(File pasta, String nome) {
        File f = new File(pasta, nome);
        int ponto = nome.lastIndexOf('.');
        String base = ponto > 0 ? nome.substring(0, ponto) : nome, fim = ponto > 0 ? nome.substring(ponto) : "";
        for (int i = 1; f.exists() && i < 1000; i++) f = new File(pasta, base + " (" + i + ")" + fim);
        return f;
    }

    /** Lê "rgb(7, 3, 15)" ou "rgba(7 3 15 / 1)"; devolve 0 se não der para ler ou for transparente. */
    static int lerCor(String t) {
        if (t == null) return 0;
        int a = t.indexOf('('), b = t.indexOf(')');
        if (a < 0 || b < a) return 0;
        String[] p = t.substring(a + 1, b).trim().toLowerCase(Locale.ROOT).split("[,\\s/]+");
        try {
            if (p.length < 3) return 0;
            if (p.length >= 4 && Float.parseFloat(p[3]) < 0.5f) return 0;
            return Color.rgb(parte255(p[0]), parte255(p[1]), parte255(p[2]));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parte255(String s) {
        return Math.max(0, Math.min(255, Math.round(Float.parseFloat(s))));
    }
}
