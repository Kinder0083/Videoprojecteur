package com.hy.osd;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Point;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class ShowReceiver extends BroadcastReceiver {
  private static View current;
  private static WindowManager wmRef;

  private static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

  @Override public void onReceive(Context ctx, Intent intent) {
    BroadcastReceiver.PendingResult pr = goAsync();
    String text = intent != null ? intent.getStringExtra("text") : null;
    if (text == null) text = "";
    int sec = clamp(intent != null ? intent.getIntExtra("sec", 6) : 6, 1, 9);
    int xp = clamp(intent != null ? intent.getIntExtra("xp", 98) : 98, 0, 100); // 0=gauche 100=droite
    int yp = clamp(intent != null ? intent.getIntExtra("yp", 3) : 3, 0, 100);   // 0=haut 100=bas
    int fsp = clamp(intent != null ? intent.getIntExtra("size", 18) : 18, 8, 48); // taille texte sp
    // couleur de fond : "level" (info/attention/alerte) ou "bg" (#rrggbb ou #aarrggbb)
    int bgTmp = 0xE01565C0; // bleu par defaut (info)
    String lvl = intent != null ? intent.getStringExtra("level") : null;
    if (lvl != null) {
      String l = lvl.toLowerCase();
      if (l.startsWith("aler") || l.equals("red") || l.equals("rouge") || l.equals("danger")) bgTmp = 0xE0C62828;   // rouge
      else if (l.startsWith("warn") || l.startsWith("atten") || l.equals("orange")) bgTmp = 0xE0EF6C00;             // orange
      else if (l.equals("ok") || l.equals("vert") || l.equals("green") || l.equals("success")) bgTmp = 0xE02E7D32;  // vert
    }
    String bgStr = intent != null ? intent.getStringExtra("bg") : null;
    if (bgStr != null && bgStr.length() > 0) {
      try {
        String hs = bgStr.trim();
        if (hs.startsWith("#")) hs = hs.substring(1);
        long val = Long.parseLong(hs, 16);
        if (hs.length() <= 6) val |= 0xE0000000L; // ajoute l'alpha si absent
        bgTmp = (int) val;
      } catch (Throwable t) {}
    }
    Context app = ctx.getApplicationContext();
    WindowManager wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
    wmRef = wm;
    Handler h = new Handler(Looper.getMainLooper());
    h.post(new ShowTask(app, wm, h, pr, text, sec, xp, yp, fsp, bgTmp));
  }

  static final class ShowTask implements Runnable {
    final Context app; final WindowManager wm; final Handler h;
    final BroadcastReceiver.PendingResult pr;
    final String text; final int sec, xp, yp, fsp, bg;
    ShowTask(Context app, WindowManager wm, Handler h, BroadcastReceiver.PendingResult pr,
             String text, int sec, int xp, int yp, int fsp, int bg) {
      this.app = app; this.wm = wm; this.h = h; this.pr = pr;
      this.text = text; this.sec = sec; this.xp = xp; this.yp = yp; this.fsp = fsp; this.bg = bg;
    }
    public void run() {
      View v = null;
      try {
        removeCurrent();
        TextView tv = new TextView(app);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, (float) fsp);
        tv.setPadding(46, 26, 46, 26);
        Point scr = new Point();
        try { wm.getDefaultDisplay().getRealSize(scr); } catch (Throwable t) { scr.x = 1920; scr.y = 1080; }
        int W = scr.x > 0 ? scr.x : 1920;
        int H = scr.y > 0 ? scr.y : 1080;
        tv.setMaxWidth((int) (W * 0.9));
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(28f);
        tv.setBackground(d);
        tv.setElevation(28f);
        int un = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        tv.measure(un, un);
        int bw = tv.getMeasuredWidth();
        int bh = tv.getMeasuredHeight();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
              | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
              | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = Math.round((xp / 100f) * Math.max(0, W - bw));  // fraction d'alignement
        lp.y = Math.round((yp / 100f) * Math.max(0, H - bh));
        wm.addView(tv, lp);
        current = tv; v = tv;
      } catch (Throwable t) {}
      h.postDelayed(new RemoveTask(v, pr), sec * 1000L);
    }
  }

  static final class RemoveTask implements Runnable {
    final View fv; final BroadcastReceiver.PendingResult pr;
    RemoveTask(View fv, BroadcastReceiver.PendingResult pr) { this.fv = fv; this.pr = pr; }
    public void run() {
      if (current == fv) removeCurrent();
      try { pr.finish(); } catch (Throwable t) {}
    }
  }

  private static void removeCurrent() {
    if (current != null && wmRef != null) { try { wmRef.removeViewImmediate(current); } catch (Throwable t) {} current = null; }
  }
}
