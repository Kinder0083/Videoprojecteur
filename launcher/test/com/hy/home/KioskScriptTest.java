package com.hy.home;

/**
 * Réglages du script injecté et jeton du pont. Le comportement du script lui-même (réglages HA, en-tête, zoom, état,
 * appui, rafale et carte figée, carte recréée, jeton sur chaque appel) est testé en l'exécutant :
 * launcher/test/kiosk-behavior.js, lancé par tools/run-tests.sh.
 */
public final class KioskScriptTest {
  private KioskScriptTest() {}

  public static void run() {
    T.eq("12 pas par seconde", 83, KioskScript.CALM_MS);
    T.eq("recherche rapprochée pendant ~10 s", 120, KioskScript.RESCAN_STEPS);
    T.eq("rafale de 10 s", 10000, KioskScript.BURST_MS);
    T.eq("appel de rafale côté app", "window.__hy&&window.__hy.burst&&window.__hy.burst(10000)", KioskScript.BURST_CALL);
    T.eq("jeton hexadécimal", "00ff7f80", KioskScript.token(new byte[] {0, -1, 127, -128}));
    T.eq("jeton de 16 octets : 32 caractères", 32, KioskScript.token(new byte[16]).length());
    T.ok("pont et jeton passés au script", KioskScript.build("Autre", 1.0, "abc123").contains("var TK='abc123';")
        && KioskScript.build("Autre", 1.0, "abc123").contains("Autre.onStatus(TK,"));
  }
}
