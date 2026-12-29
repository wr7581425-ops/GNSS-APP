package br.com.coletoragnss.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.ar.core.Anchor;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Coordinates2d;
import com.google.ar.core.DepthPoint;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Point;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.Trackable;
import com.google.ar.core.TrackingFailureReason;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

import org.json.JSONArray;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Trena pela câmera (realidade aumentada, ARCore): mira no centro da tela, marca o primeiro ponto e os seguintes
 * e mostra a distância de cada trecho e o total. As medidas são aproximadas e não têm coordenada: não viram ponto do levantamento.
 */
public class TrenaActivity extends Activity implements GLSurfaceView.Renderer {
    static final int SEM_SUPORTE = 10, SEM_INSTALAR = 11, ERRO = 12;

    /** O que a tela desenha: montado na linha de execução do OpenGL e lido pela da interface. */
    private static final class Quadro {
        float[] vp;
        float[][] pts;
        float[] mira;
        float[] dir;
        boolean fecha, noInicio;
        String aviso;
    }

    private Session sessao;
    private boolean pediuInstalar;
    private GLSurfaceView gl;
    private Desenho desenho;
    private TextView texto;
    private Button marcar, desfazer, limpar, concluir;
    private volatile Quadro quadro = new Quadro();
    private volatile boolean querMarcar, querDesfazer, querLimpar, querFoto;
    private boolean saindo;

    // só na linha de execução do OpenGL
    private final List<Anchor> pontos = new ArrayList<>();
    private boolean fechado;
    private float[] dir; // para onde era a direita de quem mediu, no último ponto marcado
    private int tex, prog, w = 1, h = 1;
    private static final float[] TELA = {-1, -1, 1, -1, -1, 1, 1, 1};
    private final FloatBuffer pos = floats(8), uv = floats(8);

    private static FloatBuffer floats(int n) {
        return ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pediuInstalar = b != null && b.getBoolean("pediu");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pos.put(TELA).position(0);
        FrameLayout raiz = new FrameLayout(this);
        gl = new GLSurfaceView(this);
        gl.setPreserveEGLContextOnPause(true);
        gl.setEGLContextClientVersion(2);
        gl.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        gl.setRenderer(this);
        gl.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        raiz.addView(gl);
        desenho = new Desenho(this);
        raiz.addView(desenho);

        texto = new TextView(this);
        texto.setTextColor(Color.WHITE);
        texto.setTextSize(17);
        texto.setGravity(Gravity.CENTER);
        texto.setPadding(dp(14), dp(10), dp(14), dp(10));
        texto.setBackground(fundo(0xCC05080F, 14));
        FrameLayout.LayoutParams lt = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        lt.setMargins(dp(14), dp(40), dp(14), 0);
        raiz.addView(texto, lt);

        LinearLayout baixo = new LinearLayout(this);
        baixo.setOrientation(LinearLayout.VERTICAL);
        marcar = botao("Marcar 1º ponto", 0xFF1F66F5, 20, 66);
        marcar.setOnClickListener(v -> { querMarcar = true; v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); });
        LinearLayout.LayoutParams lm = new LinearLayout.LayoutParams(-1, dp(66));
        lm.setMargins(0, 0, 0, dp(10));
        baixo.addView(marcar, lm);
        LinearLayout linha = new LinearLayout(this);
        desfazer = botao("Desfazer", 0xE60C1424, 15, 54);
        desfazer.setOnClickListener(v -> querDesfazer = true);
        limpar = botao("Limpar", 0xE60C1424, 15, 54);
        limpar.setOnClickListener(v -> querLimpar = true);
        concluir = botao("Concluir", 0xE60C1424, 15, 54);
        concluir.setOnClickListener(v -> terminar());
        for (Button x : new Button[]{desfazer, limpar, concluir}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(54), 1);
            if (x != desfazer) l.leftMargin = dp(8);
            linha.addView(x, l);
        }
        baixo.addView(linha);
        FrameLayout.LayoutParams lb = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lb.setMargins(dp(14), 0, dp(14), dp(34));
        raiz.addView(baixo, lb);
        setContentView(raiz);
    }

    private GradientDrawable fundo(int cor, int raio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(raio));
        return g;
    }

    private Button botao(String t, int cor, int tam, int alt) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(tam);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(dp(alt));
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setStateListAnimator(null);
        b.setBackground(fundo(cor, 14));
        return b;
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("pediu", pediuInstalar);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (saindo) return;
        try {
            if (sessao == null) {
                if (ArCoreApk.getInstance().requestInstall(this, !pediuInstalar) == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    pediuInstalar = true; // a loja abre por cima; ao voltar, este método roda de novo
                    return;
                }
                sessao = new Session(this);
                Config c = new Config(sessao);
                c.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
                c.setFocusMode(Config.FocusMode.AUTO);
                c.setUpdateMode(Config.UpdateMode.LATEST_CAMERA_IMAGE);
                c.setLightEstimationMode(Config.LightEstimationMode.DISABLED);
                if (sessao.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) c.setDepthMode(Config.DepthMode.AUTOMATIC);
                sessao.configure(c);
            }
            sessao.resume();
            gl.onResume();
        } catch (UnavailableUserDeclinedInstallationException e) {
            falha(SEM_INSTALAR, "recusou");
        } catch (com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException e) {
            falha(SEM_SUPORTE, "sem suporte");
        } catch (CameraNotAvailableException e) {
            falha(ERRO, "A câmera está em uso por outro aplicativo. Feche o outro e tente de novo.");
        } catch (Throwable e) {
            falha(ERRO, "Não consegui abrir a trena: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sessao != null) { gl.onPause(); sessao.pause(); } // primeiro o desenho, depois a câmera
    }

    @Override
    protected void onDestroy() {
        if (sessao != null) { sessao.close(); sessao = null; }
        super.onDestroy();
    }

    private void falha(int cod, String msg) {
        if (saindo) return;
        saindo = true;
        setResult(cod, new Intent().putExtra("erro", msg));
        finish();
    }

    @Override
    public void onBackPressed() { terminar(); } // voltar não perde o que já foi medido

    private void terminar() {
        if (saindo) return;
        float[][] p = quadro.pts;
        if (p == null || p.length < 2) { saindo = true; setResult(RESULT_CANCELED); finish(); return; }
        saindo = true;
        concluir.setEnabled(false);
        querFoto = true;
        gl.postDelayed(() -> entregar(null, quadro), 1500); // se a foto não sair, entrega só as medidas
    }

    private boolean entregou;

    private void entregar(Bitmap foto, Quadro q) {
        if (entregou) return;
        entregou = true;
        Intent r = new Intent();
        try {
            JSONArray a = new JSONArray();
            for (float[] p : q.pts) a.put(new JSONArray().put((double) p[0]).put((double) p[1]).put((double) p[2]));
            r.putExtra("pontos", a.toString());
            r.putExtra("fecha", q.fecha);
            if (q.dir != null) r.putExtra("dir", new JSONArray().put((double) q.dir[0]).put((double) q.dir[1]).put((double) q.dir[2]).toString());
            if (foto != null) {
                desenho.pintar(new Canvas(foto), q, false);
                float k = Math.min(1f, 1600f / Math.max(foto.getWidth(), foto.getHeight()));
                Bitmap m = Bitmap.createScaledBitmap(foto, Math.round(foto.getWidth() * k), Math.round(foto.getHeight() * k), true);
                File f = new File(getCacheDir(), "trena.jpg");
                try (FileOutputStream o = new FileOutputStream(f)) { m.compress(Bitmap.CompressFormat.JPEG, 82, o); }
                r.putExtra("foto", "trena.jpg");
            }
        } catch (Throwable ignored) { }
        setResult(r.hasExtra("pontos") ? RESULT_OK : RESULT_CANCELED, r);
        finish();
    }

    // ---------- OpenGL: imagem da câmera e posição dos pontos ----------
    @Override
    public void onSurfaceCreated(GL10 g, EGLConfig c) {
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        tex = t[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex);
        for (int[] x : new int[][]{{GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE}, {GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE}, {GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR}, {GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR}})
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, x[0], x[1]);
        prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, shader(GLES20.GL_VERTEX_SHADER, "attribute vec4 p;attribute vec2 t;varying vec2 v;void main(){gl_Position=p;v=t;}"));
        GLES20.glAttachShader(prog, shader(GLES20.GL_FRAGMENT_SHADER, "#extension GL_OES_EGL_image_external : require\nprecision mediump float;varying vec2 v;uniform samplerExternalOES s;void main(){gl_FragColor=texture2D(s,v);}"));
        GLES20.glLinkProgram(prog);
    }

    private static int shader(int tipo, String src) {
        int s = GLES20.glCreateShader(tipo);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    @Override
    public void onSurfaceChanged(GL10 g, int larg, int alt) {
        w = larg;
        h = alt;
        GLES20.glViewport(0, 0, w, h);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onDrawFrame(GL10 g) {
        GLES20.glClearColor(0, 0, 0, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Session s = sessao;
        if (s == null) return;
        try {
            s.setDisplayGeometry(getWindowManager().getDefaultDisplay().getRotation(), w, h);
            s.setCameraTextureName(tex);
            Frame f = s.update();
            if (f.getTimestamp() == 0) return;
            fundoCamera(f);
            Camera cam = f.getCamera();
            Quadro q = new Quadro();
            boolean ok = cam.getTrackingState() == TrackingState.TRACKING;
            if (querLimpar) { querLimpar = false; for (Anchor a : pontos) a.detach(); pontos.clear(); fechado = false; }
            if (querDesfazer) {
                querDesfazer = false;
                if (fechado) fechado = false;
                else if (!pontos.isEmpty()) pontos.remove(pontos.size() - 1).detach();
            }
            float[] v = new float[16], p = new float[16];
            q.vp = new float[16];
            cam.getViewMatrix(v, 0);
            cam.getProjectionMatrix(p, 0, 0.02f, 100f);
            Matrix.multiplyMM(q.vp, 0, p, 0, v, 0);
            HitResult hit = ok && !fechado ? mirar(f, cam) : null;
            if (hit != null) {
                q.mira = hit.getHitPose().getTranslation();
                if (pontos.size() >= 3) { // perto do primeiro ponto: gruda e fecha o contorno
                    float[] ini = pontos.get(0).getPose().getTranslation(), t = TrenaGeo.tela(q.vp, ini, w, h);
                    if (t != null && Math.hypot(t[0] - w / 2f, t[1] - h / 2f) < dp(26)) { q.mira = ini; q.noInicio = true; }
                }
            }
            if (querMarcar) {
                querMarcar = false;
                if (hit != null && !saindo) {
                    dir = cam.getDisplayOrientedPose().getXAxis();
                    if (q.noInicio) { fechado = true; q.mira = null; }
                    else if (pontos.isEmpty() || TrenaGeo.dist(q.mira, pontos.get(pontos.size() - 1).getPose().getTranslation()) > 0.005f) pontos.add(hit.createAnchor());
                }
            }
            q.fecha = fechado;
            q.dir = dir;
            int n = pontos.size();
            q.pts = new float[n][];
            for (int i = 0; i < n; i++) q.pts[i] = pontos.get(i).getPose().getTranslation();
            q.aviso = !ok ? aviso(cam.getTrackingFailureReason()) : fechado ? null : hit == null ? "Mire em um piso, parede ou objeto e mexa o celular devagar" : null;
            quadro = q;
            if (querFoto) { querFoto = false; final Bitmap b = foto(); runOnUiThread(() -> entregar(b, q)); }
            runOnUiThread(() -> mostrar(q));
        } catch (CameraNotAvailableException e) {
            runOnUiThread(() -> falha(ERRO, "A câmera parou. Abra a trena de novo."));
        } catch (Throwable ignored) { } // um quadro ruim não derruba a trena
    }

    private static String aviso(TrackingFailureReason r) {
        if (r == TrackingFailureReason.INSUFFICIENT_LIGHT) return "Está escuro demais. Procure mais luz";
        if (r == TrackingFailureReason.EXCESSIVE_MOTION) return "Mexa o celular mais devagar";
        if (r == TrackingFailureReason.INSUFFICIENT_FEATURES) return "Superfície muito lisa. Mire em um lugar com mais detalhes";
        if (r == TrackingFailureReason.CAMERA_UNAVAILABLE) return "A câmera está em uso por outro aplicativo";
        return "Mexa o celular devagar, de um lado para o outro, para começar";
    }

    /** Superfície que está no centro da tela. */
    private HitResult mirar(Frame f, Camera cam) {
        for (HitResult r : f.hitTest(w / 2f, h / 2f)) {
            Trackable t = r.getTrackable();
            if (r.getDistance() > 15f) continue; // longe demais para ter alguma precisão
            if (t instanceof Plane && ((Plane) t).isPoseInPolygon(r.getHitPose()) && deFrente(r.getHitPose(), cam.getPose())) return r;
            if (t instanceof DepthPoint) return r;
            if (t instanceof Point && ((Point) t).getOrientationMode() == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL) return r;
        }
        return null;
    }

    private static boolean deFrente(Pose plano, Pose cam) {
        float[] n = plano.getYAxis();
        return (cam.tx() - plano.tx()) * n[0] + (cam.ty() - plano.ty()) * n[1] + (cam.tz() - plano.tz()) * n[2] > 0;
    }

    private void fundoCamera(Frame f) {
        pos.position(0);
        uv.position(0);
        f.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, pos, Coordinates2d.TEXTURE_NORMALIZED, uv);
        pos.position(0);
        uv.position(0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(false);
        GLES20.glUseProgram(prog);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex);
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "s"), 0);
        int a = GLES20.glGetAttribLocation(prog, "p"), t = GLES20.glGetAttribLocation(prog, "t");
        GLES20.glVertexAttribPointer(a, 2, GLES20.GL_FLOAT, false, 0, pos);
        GLES20.glVertexAttribPointer(t, 2, GLES20.GL_FLOAT, false, 0, uv);
        GLES20.glEnableVertexAttribArray(a);
        GLES20.glEnableVertexAttribArray(t);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDepthMask(true);
    }

    private Bitmap foto() {
        try {
            int[] a = new int[w * h], b = new int[w * h];
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, IntBuffer.wrap(a));
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) { // de ABGR, de baixo para cima, para ARGB de cima para baixo
                    int c = a[y * w + x];
                    b[(h - 1 - y) * w + x] = 0xFF000000 | (c & 0xFF) << 16 | (c & 0xFF00) | (c >> 16) & 0xFF;
                }
            return Bitmap.createBitmap(b, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true);
        } catch (Throwable e) { return null; }
    }

    // ---------- textos e botões ----------
    private void mostrar(Quadro q) {
        if (saindo) return;
        int n = q.pts.length;
        String t;
        if (q.aviso != null) t = q.aviso;
        else if (n == 0) t = "Ponha a mira no primeiro ponto e toque em Marcar";
        else {
            float tot = TrenaGeo.total(q.pts) + (q.fecha ? TrenaGeo.dist(q.pts[n - 1], q.pts[0]) : 0);
            t = n == 1 ? "Agora mire no segundo ponto" : (q.fecha ? "Contorno fechado · perímetro " : n > 2 ? "Total " : "Distância ") + TrenaGeo.metros(tot);
        }
        if (!t.contentEquals(texto.getText())) texto.setText(t);
        String m = q.fecha ? "Contorno fechado" : q.noInicio ? "Fechar o contorno" : n == 0 ? "Marcar 1º ponto" : "Marcar " + (n + 1) + "º ponto";
        if (!m.contentEquals(marcar.getText())) marcar.setText(m);
        ligar(marcar, q.mira != null);
        ligar(desfazer, n > 0);
        ligar(limpar, n > 0);
        String c = n < 2 ? "Sair" : "Concluir";
        if (!c.contentEquals(concluir.getText())) concluir.setText(c);
        desenho.invalidate();
    }

    private static void ligar(Button b, boolean v) { if (b.isEnabled() != v) { b.setEnabled(v); b.setAlpha(v ? 1f : .45f); } }

    /** Linhas, pontos, distâncias e mira por cima da câmera. */
    private final class Desenho extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Desenho(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) { pintar(c, quadro, true); }

        void pintar(Canvas c, Quadro q, boolean comMira) {
            if (q.vp == null || q.pts == null) return;
            int W = c.getWidth(), H = c.getHeight(), n = q.pts.length;
            for (int i = 1; i < n; i++) linha(c, q.vp, q.pts[i - 1], q.pts[i], W, H, false);
            if (q.fecha) linha(c, q.vp, q.pts[n - 1], q.pts[0], W, H, false);
            else if (comMira && q.mira != null && n > 0) linha(c, q.vp, q.pts[n - 1], q.mira, W, H, true);
            for (int i = 0; i < n; i++) {
                float[] t = TrenaGeo.tela(q.vp, q.pts[i], W, H);
                if (t == null) continue;
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF1F66F5);
                c.drawCircle(t[0], t[1], dp(8), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.5f));
                p.setColor(Color.WHITE);
                c.drawCircle(t[0], t[1], dp(8), p);
            }
            if (!comMira || q.fecha) return;
            float x = W / 2f, y = H / 2f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            p.setColor(q.noInicio ? 0xFF3DDC84 : q.mira != null ? Color.WHITE : 0x99FFFFFF);
            c.drawCircle(x, y, dp(q.mira != null ? 18 : 26), p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, dp(3), p);
        }

        private void linha(Canvas c, float[] vp, float[] a, float[] b, int W, int H, boolean viva) {
            float[] t = TrenaGeo.trecho(vp, a, b, W, H);
            if (t == null) return;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(dp(6));
            p.setColor(0x99000000);
            c.drawLine(t[0], t[1], t[2], t[3], p);
            p.setStrokeWidth(dp(3));
            p.setColor(viva ? 0xFFFFC24B : Color.WHITE);
            c.drawLine(t[0], t[1], t[2], t[3], p);
            String s = TrenaGeo.metros(TrenaGeo.dist(a, b));
            float x = (t[0] + t[2]) / 2, y = (t[1] + t[3]) / 2;
            p.setTextSize(dp(17));
            p.setFakeBoldText(true);
            p.setTextAlign(Paint.Align.CENTER);
            p.setStyle(Paint.Style.FILL);
            float l = p.measureText(s) / 2 + dp(9);
            if (viva) y -= dp(34); // não cobre a mira
            p.setColor(viva ? 0xFFFFC24B : Color.WHITE);
            c.drawRoundRect(x - l, y - dp(15), x + l, y + dp(15), dp(15), dp(15), p);
            p.setColor(0xFF08121F);
            c.drawText(s, x, y + dp(6), p);
        }
    }
}
