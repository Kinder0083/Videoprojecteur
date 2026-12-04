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
    // Moteur de page qui plante en boucle : recréation immédiate la 1re fois, puis délai croissant plafonné
    T.eq("1er plantage : tout de suite", 0L, IdlePolicy.rendererDelay(1));
    T.eq("2e plantage rapproché : 5 s", 5000L, IdlePolicy.rendererDelay(2));
    T.eq("3e : 30 s", 30000L, IdlePolicy.rendererDelay(3));
    T.eq("4e et suivants : 2 min", 120000L, IdlePolicy.rendererDelay(4));
    T.eq("plafond", 120000L, IdlePolicy.rendererDelay(50));
    T.eq("série : premier plantage", 1, IdlePolicy.crashStreak(0, 0L, t0));
    T.eq("série : plantage rapproché", 3, IdlePolicy.crashStreak(2, t0, t0 + 60_000L));
    T.eq("série : plantage isolé (> 5 min) repart à 1", 1, IdlePolicy.crashStreak(4, t0, t0 + IdlePolicy.CRASH_WINDOW_MS));
  }
}
