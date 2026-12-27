// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

/** A short list of changes, shown once on the first launch of each version. */
final class WhatsNew {
  private static final String KEY = "whats_new_seen";

  private WhatsNew() {}

  static void show(Activity activity, KeyboardSettings settings) {
    String version;
    try {
      version = activity.getPackageManager()
          .getPackageInfo(activity.getPackageName(), 0).versionName;
    } catch (PackageManager.NameNotFoundException impossible) {
      return;
    }
    if (version.equals(settings.prefs.getString(KEY, ""))) return;
    settings.prefs.edit().putString(KEY, version).apply();
    boolean night = (activity.getResources().getConfiguration().uiMode
        & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    new AlertDialog.Builder(activity, night
            ? android.R.style.Theme_DeviceDefault_Dialog_Alert
            : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
        .setTitle(activity.getString(R.string.whats_new_title, version))
        .setMessage(R.string.whats_new_body)
        .setPositiveButton(R.string.whats_new_ok, null)
        .show();
  }
}
