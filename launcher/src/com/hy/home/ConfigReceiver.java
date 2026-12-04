package com.hy.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Réception de l'adresse Home Assistant. Le manifeste exige WRITE_SECURE_SETTINGS de l'émetteur : seul le shell ADB
 * (donc Home Assistant via androidtv.adb_command) la détient, une appli installée ne peut pas rediriger Maison.
 * L'adresse n'est jamais journalisée.
 */
public final class ConfigReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent intent) {
    String raw = intent == null ? null : intent.getStringExtra(HomeActivity.KEY_URL);
    String n = raw == null ? null : HomeConfig.normalizeBaseUrl(raw);
    if (n == null) { Log.w(HomeActivity.TAG, "adresse HA refusée (https obligatoire)"); return; }
    c.getSharedPreferences(HomeActivity.PREFS, Context.MODE_PRIVATE).edit().putString(HomeActivity.KEY_URL, n).commit();
    Log.i(HomeActivity.TAG, "adresse HA enregistrée");
    c.startActivity(new Intent(c, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
  }
}
