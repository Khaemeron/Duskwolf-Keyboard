// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

/** Asks for the microphone; dictation itself only ever runs on this phone. */
public final class MicPermissionActivity extends Activity {
  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (state == null) askPermission();
  }

  private void askPermission() {
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
      ready();
    else requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 1);
  }

  private void ready() {
    Toast.makeText(this, R.string.speech_ready, Toast.LENGTH_SHORT).show();
    finish();
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(code, permissions, results);
    boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
    Toast.makeText(
            this,
            granted
                ? getString(R.string.microphone_granted)
                : getString(R.string.microphone_denied),
            Toast.LENGTH_SHORT)
        .show();
    finish();
  }
}
