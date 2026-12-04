package com.hy.home;

public final class IdlePolicyTest {
  private IdlePolicyTest() {}

  public static void run() {
    long t0 = 1_000_000L;
    T.eq("délai de veille", 5L * 60 * 1000, IdlePolicy.TIMEOUT_MS);
    T.ok("actif juste après une touche", !IdlePolicy.asleep(t0, t0 + 1000, IdlePolicy.TIMEOUT_MS));
    T.ok("actif juste avant le délai", !IdlePolicy.asleep(t0, t0 + IdlePolicy.TIMEOUT_MS - 1, IdlePolicy.TIMEOUT_MS));
    T.ok("en veille au délai", IdlePolicy.asleep(t0, t0 + IdlePolicy.TIMEOUT_MS, IdlePolicy.TIMEOUT_MS));
    T.ok("horloge qui recule : reste actif", !IdlePolicy.asleep(t0, t0 - 5000, IdlePolicy.TIMEOUT_MS));
    // WebView recréée (moteur de rendu tué) : elle doit rester figée si Maison n'est pas à l'écran ou est en veille
    T.ok("page neuve, Maison visible et éveillé : active", !IdlePolicy.freezeNewPage(true, false));
    T.ok("page neuve, Netflix devant : figée", IdlePolicy.freezeNewPage(false, false));
    T.ok("page neuve, Maison en veille : figée", IdlePolicy.freezeNewPage(true, true));
    // Nouvel essai de chargement de HA : seulement quand Maison est à l'écran et éveillé, sinon reporté au retour
    T.ok("nouvel essai, Maison visible et éveillé : permis", IdlePolicy.retryNow(true, false));
    T.ok("nouvel essai, Netflix devant : reporté", !IdlePolicy.retryNow(false, false));
    T.ok("nouvel essai, Maison en veille : reporté", !IdlePolicy.retryNow(true, true));
  }
}
