package com.akhil.prohori;
import android.app.admin.DeviceAdminReceiver;
import android.content.*;
import android.os.UserHandle;
public class Admin extends DeviceAdminReceiver {
  @Override public void onPasswordFailed(Context c, Intent i, UserHandle u) {
    if (Guard.self != null && Guard.self.armed()) Guard.self.siren();
  }
}
