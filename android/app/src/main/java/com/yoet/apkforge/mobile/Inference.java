package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;

/** Runs with an isolated UID. No paths or network permissions are passed to the worker. */
public final class Inference extends Service {
  static native byte[] infer(int fd, byte[] input, int threads, int context);

  static native void cancel();

  final ExecutorService worker = Executors.newSingleThreadExecutor();
  Messenger service;

  public void onCreate() {
    super.onCreate();
    System.loadLibrary("forgeai");
    service =
        new Messenger(
            new Handler(
                Looper.getMainLooper(),
                m -> {
                  if (m.what == 2) {
                    cancel();
                    return true;
                  }
                  Messenger reply = m.replyTo;
                  Bundle b = m.getData();
                  ParcelFileDescriptor file = b.getParcelable("fd");
                  byte[] input = b.getByteArray("input");
                  int threads = m.arg1, cap = m.arg2;
                  worker.execute(
                      () -> {
                        try (ParcelFileDescriptor descriptor = file) {
                          byte[] out = infer(descriptor.getFd(), input, threads, cap);
                          Message r = Message.obtain();
                          Bundle answer = new Bundle();
                          answer.putByteArray("result", out);
                          r.setData(answer);
                          reply.send(r);
                        } catch (Exception ignored) {
                          android.os.Process.killProcess(android.os.Process.myPid());
                        }
                      });
                  return true;
                }));
  }

  public IBinder onBind(Intent intent) {
    return service.getBinder();
  }

  public void onDestroy() {
    cancel();
    worker.shutdownNow();
    super.onDestroy();
  }

  static String ask(Context context, Job job, File model, String prompt) throws Exception {
    ActivityManager am = context.getSystemService(ActivityManager.class);
    ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
    am.getMemoryInfo(info);
    long headroom = info.availMem - info.threshold;
    if (info.lowMemory || headroom < model.length() + 300 * Fileset.M)
      throw new IOException("可用内存不足 / Insufficient RAM");
    boolean small = am.isLowRamDevice() || headroom < 2400 * Fileset.M;
    int threads =
        Math.max(1, Math.min(small ? 2 : 4, Runtime.getRuntime().availableProcessors() - 1));
    int cap = small ? 1536 : 3072;
    job.phase("llama.cpp · " + threads + " threads · " + cap + " ctx");
    ArrayBlockingQueue<Messenger> link = new ArrayBlockingQueue<>(1);
    ArrayBlockingQueue<byte[]> answer = new ArrayBlockingQueue<>(1);
    ServiceConnection sc =
        new ServiceConnection() {
          public void onServiceConnected(ComponentName n, IBinder b) {
            link.offer(new Messenger(b));
          }

          public void onServiceDisconnected(ComponentName n) {
            answer.offer(new byte[0]);
          }
        };
    if (!context.bindService(new Intent(context, Inference.class), sc, BIND_AUTO_CREATE))
      throw new IOException("Isolated process unavailable");
    Messenger remote = null;
    try (ParcelFileDescriptor fd =
        ParcelFileDescriptor.open(model, ParcelFileDescriptor.MODE_READ_ONLY)) {
      for (int i = 0; i < 100 && remote == null; i++) {
        job.check();
        remote = link.poll(200, TimeUnit.MILLISECONDS);
      }
      if (remote == null) throw new IOException("llama.cpp startup timeout");
      Message msg = Message.obtain(null, 1, threads, cap);
      msg.replyTo =
          new Messenger(
              new Handler(
                  Looper.getMainLooper(),
                  m -> {
                    answer.offer(m.getData().getByteArray("result"));
                    return true;
                  }));
      Bundle b = new Bundle();
      b.putParcelable("fd", fd);
      b.putByteArray("input", prompt.getBytes(UTF_8));
      msg.setData(b);
      remote.send(msg);
      for (int i = 0; i < 1200; i++) {
        job.check();
        byte[] bytes = answer.poll(250, TimeUnit.MILLISECONDS);
        if (bytes != null) {
          if (bytes.length == 0 || bytes.length > 16384)
            throw new IOException("推理失败 / Empty or invalid response");
          return new String(bytes, UTF_8);
        }
      }
      throw new IOException("推理超时 / Inference timed out");
    } finally {
      if (remote != null)
        try {
          remote.send(Message.obtain(null, 2));
        } catch (RemoteException ignored) {
        }
      context.unbindService(sc);
    }
  }
}
