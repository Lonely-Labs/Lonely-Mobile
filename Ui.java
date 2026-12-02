package com.lonelylabs.lonelyexe;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Cores e peças de tela, no mesmo visual do site. */
final class Ui {
    static final int FUNDO = Color.parseColor("#07030F");
    static final int PAINEL = Color.parseColor("#120A29");
    static final int LINHA = Color.parseColor("#33205F");
    static final int TEXTO = Color.parseColor("#F5F1FF");
    static final int APAGADO = Color.parseColor("#B4A6D9");
    static final int ROXO = Color.parseColor("#8B2CFF");
    static final int ROXO2 = Color.parseColor("#5B0FE0");
    static final int LILAS = Color.parseColor("#C084FC");

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable caixa(Context c, int cor, int borda, float raio) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(cor);
        d.setCornerRadius(dp(c, raio));
        d.setStroke(dp(c, 1), borda);
        return d;
    }

    static TextView texto(Context c, CharSequence t, float tamanho, int cor, boolean forte) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(tamanho);
        v.setTextColor(cor);
        if (forte) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    /** Botão em forma de pílula; "marcado" usa o degradê roxo. */
    static TextView botao(Context c, String t, boolean marcado, View.OnClickListener acao) {
        TextView b = texto(c, t, 15, TEXTO, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 22), dp(c, 8), dp(c, 22), dp(c, 8));
        pintar(b, marcado);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(acao);
        return b;
    }

    static void pintar(TextView b, boolean marcado) {
        Context c = b.getContext();
        GradientDrawable d = caixa(c, PAINEL, marcado ? LILAS : LINHA, 26);
        if (marcado) {
            d.setOrientation(GradientDrawable.Orientation.TL_BR);
            d.setColors(new int[]{ROXO, ROXO2});
        }
        b.setBackground(d);
        b.setSelected(marcado);
    }
}
