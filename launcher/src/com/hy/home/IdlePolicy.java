package com.hy.home;

/** Mise en veille de l'écran Maison : sans touche pendant TIMEOUT_MS, la page HA est figée pour limiter la chauffe. */
public final class IdlePolicy {
  public static final long TIMEOUT_MS = 5L * 60 * 1000;

  private IdlePolicy() {}

  /** Une WebView recréée (moteur de rendu tué) reste figée si Maison n'est pas à l'écran ou est en veille. */
  public static boolean freezeNewPage(boolean activityResumed, boolean sleeping) { return !activityResumed || sleeping; }

  /** Nouvel essai de chargement de HA : seulement si Maison est à l'écran et éveillé ; sinon il est reporté au retour. */
  public static boolean retryNow(boolean activityResumed, boolean sleeping) { return activityResumed && !sleeping; }

  public static boolean asleep(long lastInputMs, long nowMs, long timeoutMs) {
    long idle = nowMs - lastInputMs;
    return idle >= timeoutMs;
  }
}
