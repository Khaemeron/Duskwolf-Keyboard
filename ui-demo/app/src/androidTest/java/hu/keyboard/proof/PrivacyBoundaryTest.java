// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import static org.junit.Assert.*;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class PrivacyBoundaryTest {
  @Test
  public void installedKeyboardHasNoInternetPermission() throws Exception {
    Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    String[] permissions = context.getPackageManager()
        .getPackageInfo(context.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
    assertFalse(Arrays.asList(permissions).contains(Manifest.permission.INTERNET));
    assertEquals(PackageManager.PERMISSION_DENIED,
        context.checkSelfPermission(Manifest.permission.INTERNET));
  }
}
