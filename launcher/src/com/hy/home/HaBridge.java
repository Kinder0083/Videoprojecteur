package com.hy.home;

import android.util.Log;
import android.webkit.JavascriptInterface;

/**
 * Objet « HyBridge » exposé à la page HA. Android l'expose aussi aux iframes du tableau de bord : chaque appel doit
 * porter le jeton connu du seul script injecté dans la page principale, sinon il est ignoré.
 * Les appels arrivent sur un fil JS : on les reposte sur le fil UI.
 */
public final class HaBridge {
  private final HomeActivity a;
  private final String token;
  private boolean warned;

  HaBridge(HomeActivity a, String token) { this.a = a; this.token = token; }

  private boolean allowed(String t) {
    if (token.equals(t)) return true;
    if (!warned) { warned = true; Log.w(HomeActivity.TAG, "appel du pont sans jeton valide ignoré (iframe ?)"); }
    return false;
  }

  @JavascriptInterface public void onStatus(String t, String payload) { if (allowed(t)) a.ui.post(new StatusTask(a, payload)); }

  @JavascriptInterface public void onPress(String t, String entityId, boolean ok) { if (allowed(t)) a.ui.post(new PressTask(a, entityId, ok)); }

  @JavascriptInterface public void log(String t, String msg) { if (allowed(t)) Log.i(HomeActivity.TAG, "js: " + msg); }

  static final class StatusTask implements Runnable {
    final HomeActivity a; final String payload;
    StatusTask(HomeActivity a, String payload) { this.a = a; this.payload = payload; }
    @Override public void run() { a.onStatus(payload); }
  }

  static final class PressTask implements Runnable {
    final HomeActivity a; final String id; final boolean ok;
    PressTask(HomeActivity a, String id, boolean ok) { this.a = a; this.id = id; this.ok = ok; }
    @Override public void run() { a.onPress(id, ok); }
  }
}
