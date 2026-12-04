package com.hy.home;

/** Mise en veille de l'écran Maison : sans touche pendant TIMEOUT_MS, la page HA est figée pour limiter la chauffe. */
public final class IdlePolicy {
  public static final long TIMEOUT_MS = 5L * 60 * 1000;

  private IdlePolicy() {}

  /** Une WebView recréée (moteur de rendu tué) reste figée si Maison n'est pas à l'écran ou est en veille. */
  public static boolean freezeNewPage(boolean activityResumed, boolean sleeping) { return !activityResumed || sleeping; }

  /** Nouvel essai de chargement de HA : seulement si Maison est à l'écran et éveillé ; sinon il est reporté au retour. */
  public static boolean retryNow(boolean activityResumed, boolean sleeping) { return activityResumed && !sleeping; }

  /** Deux plantages du moteur de page espacés de moins que cette durée font partie de la même série. */
  public static final long CRASH_WINDOW_MS = 5L * 60 * 1000;

  /** Longueur de la série de plantages après un nouveau plantage à nowMs (le précédent était à lastMs). */
  public static int crashStreak(int prevStreak, long lastMs, long nowMs) {
    return prevStreak > 0 && nowMs - lastMs < CRASH_WINDOW_MS ? prevStreak + 1 : 1;
  }

  /** Délai avant de recréer la page : immédiat la 1re fois, puis 5 s, 30 s et 2 min (moteur qui plante en boucle). */
  public static long rendererDelay(int streak) {
    if (streak <= 1) return 0L;
    if (streak == 2) return 5000L;
    if (streak == 3) return 30000L;
    return 120000L;
  }

  public static boolean asleep(long lastInputMs, long nowMs, long timeoutMs) {
    long idle = nowMs - lastInputMs;
    return idle >= timeoutMs;
  }
}
