package com.akhil.prohori;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.os.*;
import android.webkit.*;
public class MainActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    WebView w = new WebView(this);
    w.getSettings().setJavaScriptEnabled(true);
    w.setBackgroundColor(0xff171a2b);
    w.addJavascriptInterface(this, "N");
    w.loadUrl("file:///android_asset/index.html");
    setContentView(w);
    requestPermissions(Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"} : new String[]{"android.permission.RECORD_AUDIO"}, 1);
  }
  SharedPreferences p() { return getSharedPreferences("p", 0); }
  void send(String action) { startForegroundService(new Intent(this, Guard.class).setAction(action)); }
  @JavascriptInterface public String state() {
    Guard g = Guard.self;
    return (p().contains("pin")?1:0)+","+(p().getBoolean("armed",false)?1:0)+","+(g!=null&&g.ringing?1:0)+","+(p().getBoolean("finder",false)?1:0)+","+p().getInt("claps",3)+","+(g!=null&&g.warning?1:0)+","+p().getString("sound","siren")+","+android.net.Uri.encode(p().getString("name",""));
  }
  @JavascriptInterface public void setPin(String s) { if (!p().contains("pin") && s.matches("\\d{4,8}")) p().edit().putString("pin", s).commit(); }
  @JavascriptInterface public void arm() { if (p().contains("pin")) { p().edit().putBoolean("armed",true).commit(); send("arm"); } }
  @JavascriptInterface public boolean disarm(String s) {
    if (!s.equals(p().getString("pin",null))) return false;
    p().edit().putBoolean("armed",false).commit(); send("stop"); return true;
  }
  @JavascriptInterface public void finder(boolean on, int n) { p().edit().putBoolean("finder",on).putInt("claps",n).commit(); send("sync"); }
  private android.media.MediaPlayer preview;
  // Sound changes are locked while guarding, so a stranger cannot silence the alarm.
  @JavascriptInterface public void sound(String m) { if (!p().getBoolean("armed",false)) p().edit().putString("sound",m).commit(); }
  @JavascriptInterface public void pick() {
    if (p().getBoolean("armed",false)) return;
    runOnUiThread(() -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 2));
  }
  @JavascriptInterface public void play() {
    runOnUiThread(() -> {
      stopPreview();
      preview = Guard.player(this);
      if (preview == null) { android.widget.Toast.makeText(this,"The siren plays only during an alarm",0).show(); return; }
      preview.start();
      new Handler(Looper.getMainLooper()).postDelayed(this::stopPreview, 3000);
    });
  }
  void stopPreview() { if (preview != null) { preview.release(); preview = null; } }
  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req != 2 || res != RESULT_OK || d == null) return;
    try (java.io.InputStream in = getContentResolver().openInputStream(d.getData());
         java.io.OutputStream out = openFileOutput("sound", 0)) {
      byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) out.write(b,0,n);
      String name = "My sound";
      try (android.database.Cursor c = getContentResolver().query(d.getData(),null,null,null,null)) {
        if (c != null && c.moveToFirst()) name = c.getString(c.getColumnIndexOrThrow("_display_name"));
      }
      p().edit().putString("sound","custom").putString("name",name).commit();
    } catch (Exception e) { android.widget.Toast.makeText(this,"Could not read that file",0).show(); }
  }
  @JavascriptInterface public void admin() {
    runOnUiThread(() -> startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
      .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, Admin.class))));
  }
}
