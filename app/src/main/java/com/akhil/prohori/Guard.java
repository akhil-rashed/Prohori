package com.akhil.prohori;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.hardware.*;
import android.hardware.camera2.CameraManager;
import android.media.*;
import android.os.*;

public class Guard extends Service implements SensorEventListener {
  static Guard self;
  volatile boolean ringing, warning, listening;
  private final Handler h = new Handler(Looper.getMainLooper());
  private long armedAt;
  private float[] last;
  private float near = -1;
  private PowerManager.WakeLock lock;
  private final Runnable fire = this::siren;
  private final BroadcastReceiver screen = new BroadcastReceiver() {
    public void onReceive(Context c, Intent i) { trip(); }
  };
  SharedPreferences p() { return getSharedPreferences("p", 0); }
  boolean armed() { return p().getBoolean("armed", false); }
  public IBinder onBind(Intent i) { return null; }

  public void onCreate() {
    self = this;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("g","Guard",NotificationManager.IMPORTANCE_LOW));
    lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "prohori:g");
    lock.acquire();
    IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
    f.addAction(Intent.ACTION_USER_PRESENT);
    registerReceiver(screen, f);
    SensorManager s = getSystemService(SensorManager.class);
    for (int t : new int[]{Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_PROXIMITY}) {
      Sensor x = s.getDefaultSensor(t);
      if (x != null) s.registerListener(this, x, SensorManager.SENSOR_DELAY_NORMAL);
    }
  }

  public int onStartCommand(Intent i, int flags, int id) {
    String a = i == null ? "sync" : i.getAction();
    Notification n = new Notification.Builder(this,"g").setSmallIcon(R.drawable.fg).setContentTitle("Prohori is on watch")
      .setContentText("Tap to open").setOngoing(true)
      .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE)).build();
    boolean mic = p().getBoolean("finder",false) && checkSelfPermission("android.permission.RECORD_AUDIO")==0;
    if (Build.VERSION.SDK_INT >= 34) {
      try { startForeground(1,n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE | (mic?ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE:0)); }
      catch (SecurityException e) { mic = false; startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); }
    } else startForeground(1,n);
    if ("arm".equals(a)) { armedAt = SystemClock.elapsedRealtime(); last = null; }
    if ("stop".equals(a)) { ringing = false; warning = false; h.removeCallbacks(fire); }
    if (mic && !listening) { listening = true; new Thread(this::listen).start(); }
    if (!mic) listening = false;
    if (!armed() && !mic && !ringing) stopSelf();
    return START_STICKY;
  }

  // Gives the owner 10 seconds to enter the PIN before the siren starts.
  void trip() {
    if (!armed() || ringing || warning || SystemClock.elapsedRealtime()-armedAt < 8000) return;
    warning = true;
    getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(400,255));
    h.postDelayed(fire, 10000);
  }

  public void onSensorChanged(SensorEvent e) {
    if (e.sensor.getType() == Sensor.TYPE_PROXIMITY) {
      if (near >= 0 && e.values[0] < near) trip();
      near = e.values[0]; return;
    }
    if (last != null && Core.jolt(e.values[0]-last[0], e.values[1]-last[1], e.values[2]-last[2]) > 1.2f) trip();
    last = e.values.clone();
  }
  public void onAccuracyChanged(Sensor s, int a) {}

  synchronized void siren() {
    if (ringing) return;
    ringing = true; warning = false;
    new Thread(() -> {
      MediaPlayer mp = player(this);
      if (mp != null) { mp.setLooping(true); mp.start(); }
      int rate = 22050; short[] buf = new short[rate/10];
      AudioTrack t = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
        buf.length*4, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE);
      AudioManager am = getSystemService(AudioManager.class);
      CameraManager cam = getSystemService(CameraManager.class);
      Vibrator v = getSystemService(Vibrator.class);
      String sos = "101010001110111011100010101000000";
      double ph = 0; int k = 0; if (mp == null) t.play();
      while (ringing) {
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        for (int j=0;j<buf.length;j++) { ph += 2*Math.PI*(700+1400.0*((k%8)*buf.length+j)/(8*buf.length))/rate; buf[j]=(short)(Math.sin(ph)>0?26000:-26000); }
        if (mp == null) t.write(buf,0,buf.length); else SystemClock.sleep(100);
        torch(cam, sos.charAt((k*2/3)%sos.length())=='1');
        if (k%10==0) v.vibrate(VibrationEffect.createOneShot(600,255));
        k++;
      }
      if (mp != null) mp.release();
      t.release(); torch(cam,false); v.cancel();
    }).start();
  }
  // null means the built-in siren.
  static MediaPlayer player(Context c) {
    String m = c.getSharedPreferences("p",0).getString("sound","siren");
    if (m.equals("siren")) return null;
    try {
      MediaPlayer mp = new MediaPlayer();
      mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
      if (m.equals("sos")) mp.setDataSource(c, android.net.Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.sos));
      else mp.setDataSource(new java.io.File(c.getFilesDir(),"sound").getPath());
      mp.prepare(); return mp;
    } catch (Exception e) { return null; }
  }
  private void torch(CameraManager c, boolean on) {
    try { c.setTorchMode(c.getCameraIdList()[0], on); } catch (Exception ignored) {}
  }

  // Counts short, loud bursts: claps (noisy) or whistle chirps (tonal).
  private void listen() {
    int rate = 16000;
    try {
      AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, 16, 2, 8192);
      r.startRecording();
      short[] b = new short[512];
      double floor = 500; long first = 0, prev = 0; int count = 0; boolean loud = false;
      while (listening) {
        if (r.read(b,0,b.length) < b.length) continue;
        double sum = 0; for (short s : b) sum += (double)s*s;
        double rms = Math.sqrt(sum/b.length);
        boolean now = rms > Math.max(2500, floor*4);
        long ms = SystemClock.elapsedRealtime();
        if (now && !loud && ms-prev > 180) {
          if (ms-first > 2500) { count = 0; first = ms; }
          prev = ms;
          if (++count >= p().getInt("claps",3) && !ringing) { count = 0; siren(); }
        }
        loud = now;
        if (!now) floor = floor*0.95 + rms*0.05;
      }
      r.release();
    } catch (Exception e) { listening = false; }
  }

  public void onDestroy() {
    ringing = false; listening = false; self = null;
    h.removeCallbacks(fire);
    unregisterReceiver(screen);
    getSystemService(SensorManager.class).unregisterListener(this);
    lock.release();
  }
}
