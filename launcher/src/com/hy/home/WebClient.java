package com.hy.home;

import android.net.http.SslError;
import android.util.Log;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Garde la navigation dans Home Assistant, signale les erreurs et la mort du moteur de rendu. */
public final class WebClient extends WebViewClient {
  private final HomeActivity a;

  WebClient(HomeActivity a) { this.a = a; }

  @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
    String url = r.getUrl().toString();
    if (HomeConfig.isInside(a.base, url)) return false;
    Log.w(HomeActivity.TAG, "navigation hors de Home Assistant bloquée");
    return true;
  }

  @Override public void onPageFinished(WebView v, String url) { a.onPageReady(); }

  @Override public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
    if (req != null && req.isForMainFrame()) a.onLoadError(err.getErrorCode() + " " + err.getDescription());
  }

  /** HA qui redémarre ou proxy en erreur (5xx) : même traitement qu'une erreur réseau, avec nouvel essai. */
  @Override public void onReceivedHttpError(WebView v, WebResourceRequest req, WebResourceResponse resp) {
    if (req != null && req.isForMainFrame() && resp != null && HomeConfig.httpFailure(resp.getStatusCode())) {
      a.onLoadError("HTTP " + resp.getStatusCode());
    }
  }

  /**
   * Certificat refusé (expiré, ou horloge du projecteur fausse avant la synchro réseau) : on refuse toujours, et
   * si c'est le chargement de la page HA on affiche l'erreur avec nouvel essai au lieu d'une page vide.
   */
  @Override public void onReceivedSslError(WebView v, SslErrorHandler h, SslError e) {
    h.cancel();
    if (!a.pageReady && e != null && HomeConfig.isInside(a.base, e.getUrl())) {
      a.onLoadError("certificat refusé (" + e.getPrimaryError() + ")");
    }
  }

  @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
    a.onRendererGone();
    return true;
  }
}
