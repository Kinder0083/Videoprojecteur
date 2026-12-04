package com.hy.home;

import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;

/**
 * Client « chrome » de la WebView qui n'envoie pas les messages de la console JS dans logcat : par défaut ils y
 * sont écrits avec l'URL de la page (donc l'adresse réelle de Home Assistant), et l'enregistreur journal.sh garde
 * logcat sur le projecteur. Les messages utiles du launcher passent par HyBridge.log, sans adresse.
 */
public final class QuietChrome extends WebChromeClient {
  @Override public boolean onConsoleMessage(ConsoleMessage m) { return true; }
}
