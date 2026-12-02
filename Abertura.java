package com.lonelylabs.lonelyexe;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Tela de abertura: mesmo desenho da abertura do site, com a caixa de leite flutuando. */
final class Abertura extends View {
    private final Bitmap caixa;
    private final float d;
    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint texto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brilho = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trilha = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint enche = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF retangulo = new RectF();
    private final Path recorte = new Path();
    private final ValueAnimator relogio = ValueAnimator.ofFloat(0f, 1f);
    private Shader fundo;
    private int fundoL, fundoA;
    private float fase;
    private boolean escondendo;

    Abertura(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        caixa = BitmapFactory.decodeResource(c.getResources(), R.drawable.caixa);
        brilho.setShader(new RadialGradient(0, 0, 150 * d, 0xAA8B2CFF, 0x008B2CFF, Shader.TileMode.CLAMP));
        trilha.setColor(0xFF2B1760);
        enche.setShader(new LinearGradient(0, 0, 90 * d, 0, 0xFF8B2CFF, 0xFFC084FC, Shader.TileMode.CLAMP));
        relogio.setDuration(1800);
        relogio.setRepeatCount(ValueAnimator.INFINITE);
        relogio.setInterpolator(new LinearInterpolator());
        relogio.addUpdateListener(a -> {
            fase = (Float) a.getAnimatedValue();
            invalidate();
        });
        setClickable(true); // não deixa o toque passar para o site enquanto a abertura está na tela
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE && !relogio.isStarted()) relogio.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        relogio.cancel();
        super.onDetachedFromWindow();
    }

    void mostrar() {
        animate().cancel();
        escondendo = false;
        setAlpha(1f);
        setVisibility(VISIBLE);
        if (!relogio.isStarted()) relogio.start();
    }

    void esconder() {
        if (getVisibility() != VISIBLE || escondendo) return;
        escondendo = true;
        animate().alpha(0f).setDuration(450).withEndAction(() -> {
            setVisibility(GONE);
            relogio.cancel();
            escondendo = false;
        }).start();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (fundo == null || w != fundoL || h != fundoA) {
            fundo = new RadialGradient(w * .5f, h * .4f, Math.max(w, h) * .75f,
                    new int[]{0xFF2A0B6B, 0xFF07030F}, new float[]{0f, .72f}, Shader.TileMode.CLAMP);
            fundoL = w;
            fundoA = h;
        }
        pincel.setShader(fundo);
        c.drawRect(0, 0, w, h, pincel);
        pincel.setShader(null);

        float cx = w / 2f, topo = (h - 406 * d) / 2f, cy = topo + 130 * d;
        float onda = (float) Math.sin(fase * 2 * Math.PI);

        // brilho roxo atrás da caixa
        brilho.setAlpha(Math.round(190 + 50 * onda));
        c.save();
        c.translate(cx, cy);
        c.drawCircle(0, 0, 150 * d, brilho);
        c.restore();

        // caixa de leite
        float escala = Math.min(220 * d / caixa.getWidth(), 260 * d / caixa.getHeight());
        float lc = caixa.getWidth() * escala, la = caixa.getHeight() * escala;
        retangulo.set(cx - lc / 2, cy - la / 2 + onda * 5 * d, cx + lc / 2, cy + la / 2 + onda * 5 * d);
        c.drawBitmap(caixa, null, retangulo, pincel);

        texto.setTextAlign(Paint.Align.CENTER);
        texto.setLetterSpacing(0f);
        texto.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        texto.setTextSize(14 * d);
        texto.setColor(0xFFCFC2F2);
        c.drawText("Lønely Labs apresenta", cx, topo + 285 * d, texto);

        // Lonely.exe
        texto.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        texto.setTextSize(44 * d);
        texto.setLetterSpacing(-0.02f);
        texto.setTextAlign(Paint.Align.LEFT);
        float wl = texto.measureText("Lonely"), we = texto.measureText(".exe");
        float x0 = cx - (wl + we) / 2f, yt = topo + 338 * d;
        texto.setColor(0xFFF5F1FF);
        c.drawText("Lonely", x0, yt, texto);
        texto.setColor(0xFFC084FC);
        c.drawText(".exe", x0 + wl, yt, texto);

        // barra de carregamento
        float bl = cx - 110 * d, bt = topo + 360 * d;
        retangulo.set(bl, bt, bl + 220 * d, bt + 6 * d);
        c.drawRoundRect(retangulo, 3 * d, 3 * d, trilha);
        recorte.reset();
        recorte.addRoundRect(retangulo, 3 * d, 3 * d, Path.Direction.CW);
        c.save();
        c.clipPath(recorte);
        c.translate(bl + fase * (220 + 90) * d - 90 * d, bt);
        retangulo.set(0, 0, 90 * d, 6 * d);
        c.drawRoundRect(retangulo, 3 * d, 3 * d, enche);
        c.restore();

        texto.setLetterSpacing(0f);
        texto.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        texto.setTextSize(14 * d);
        texto.setTextAlign(Paint.Align.CENTER);
        texto.setColor(0xFFCFC2F2);
        c.drawText("Preparando os jogos...", cx, topo + 398 * d, texto);
    }
}
