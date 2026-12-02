package com.lonelylabs.lonelyexe;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tela mostrada quando o site não abre (sem internet, site fora do ar ou sem navegador interno). */
final class SemRede extends LinearLayout {
    private final TextView mensagem;
    private final TextView tentar;

    SemRede(Context c, Runnable aoTentar, Runnable aoAbrirNavegador) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        int lado = Ui.dp(c, 28);
        setPadding(lado, lado, lado, lado);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        fundo.setGradientRadius(Ui.dp(c, 560));
        fundo.setGradientCenter(0.5f, 0.3f);
        fundo.setColors(new int[]{0xFF2A0B6B, 0xFF07030F});
        setBackground(fundo);
        setClickable(true);
        setVisibility(GONE);

        ImageView arte = new ImageView(c);
        arte.setImageResource(R.drawable.caixa);
        arte.setAlpha(0.6f);
        arte.setAdjustViewBounds(true);
        addView(arte, new LinearLayout.LayoutParams(Ui.dp(c, 120), Ui.dp(c, 140)));

        TextView titulo = Ui.texto(c, "Sem conexão", 26, Ui.TEXTO, true);
        titulo.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pt = new LinearLayout.LayoutParams(-2, -2);
        pt.topMargin = Ui.dp(c, 18);
        addView(titulo, pt);

        mensagem = Ui.texto(c, "", 15, Ui.APAGADO, false);
        mensagem.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pm = new LinearLayout.LayoutParams(-2, -2);
        pm.topMargin = Ui.dp(c, 8);
        addView(mensagem, pm);

        tentar = Ui.botao(c, "Tentar de novo", true, v -> aoTentar.run());
        LinearLayout.LayoutParams pb = new LinearLayout.LayoutParams(Ui.dp(c, 240), -2);
        pb.topMargin = Ui.dp(c, 26);
        addView(tentar, pb);

        TextView navegador = Ui.botao(c, "Abrir no navegador", false, v -> aoAbrirNavegador.run());
        LinearLayout.LayoutParams pn = new LinearLayout.LayoutParams(Ui.dp(c, 240), -2);
        pn.topMargin = Ui.dp(c, 10);
        addView(navegador, pn);
    }

    void mostrar(String texto, boolean podeTentar) {
        mensagem.setText(texto);
        tentar.setVisibility(podeTentar ? VISIBLE : GONE);
        setVisibility(VISIBLE);
    }

    void esconder() {
        setVisibility(View.GONE);
    }
}
