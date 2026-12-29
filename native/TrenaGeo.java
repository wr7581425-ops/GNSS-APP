package br.com.coletoragnss.app;

import java.util.Locale;

/** Contas da trena (sem nada do Android, para poder testar fora do aparelho). */
final class TrenaGeo {
    private TrenaGeo() {}

    static float dist(float[] a, float[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    static float total(float[][] p) {
        float t = 0;
        for (int i = 1; i < p.length; i++) t += dist(p[i - 1], p[i]);
        return t;
    }

    /** Matriz (em colunas, como no OpenGL) vezes o ponto. */
    static float[] clip(float[] m, float[] p) {
        float[] r = new float[4];
        for (int i = 0; i < 4; i++) r[i] = m[i] * p[0] + m[4 + i] * p[1] + m[8 + i] * p[2] + m[12 + i];
        return r;
    }

    private static final float PERTO = 0.02f;

    private static float[] px(float[] c, int w, int h) {
        return new float[]{(c[0] / c[3] + 1) / 2 * w, (1 - c[1] / c[3]) / 2 * h};
    }

    /** Ponto na tela, ou null se estiver atrás da câmera. */
    static float[] tela(float[] m, float[] p, int w, int h) {
        float[] c = clip(m, p);
        return c[3] < PERTO ? null : px(c, w, h);
    }

    /** Trecho na tela {x1,y1,x2,y2}; corta a parte que fica atrás da câmera. */
    static float[] trecho(float[] m, float[] a, float[] b, int w, int h) {
        float[] p = clip(m, a), q = clip(m, b);
        if (p[3] < PERTO && q[3] < PERTO) return null;
        if (p[3] < PERTO) p = corta(p, q);
        else if (q[3] < PERTO) q = corta(q, p);
        float[] u = px(p, w, h), v = px(q, w, h);
        return new float[]{u[0], u[1], v[0], v[1]};
    }

    private static float[] corta(float[] fora, float[] dentro) {
        float t = (PERTO - fora[3]) / (dentro[3] - fora[3]);
        float[] r = new float[4];
        for (int i = 0; i < 4; i++) r[i] = fora[i] + (dentro[i] - fora[i]) * t;
        return r;
    }

    static String metros(float d) {
        return d < 1 ? String.format(Locale.US, "%.1f cm", d * 100) : String.format(Locale.US, "%.2f m", d);
    }
}
