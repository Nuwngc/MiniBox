package top.niunaijun.blackbox.utils;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import java.io.File;
import java.io.FileOutputStream;

import top.niunaijun.blackbox.BlackBoxCore;

/** Chạy trong tiến trình app ảo: chụp ảnh nhỏ màn hình mỗi 2 giây khi app đang hiện. */
public class ScreenSnapshot implements Application.ActivityLifecycleCallbacks {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String packageName;
    private final int userId;
    private Activity current;

    private ScreenSnapshot(String packageName, int userId) {
        this.packageName = packageName;
        this.userId = userId;
    }

    public static void install(Application application, String packageName, int userId) {
        if (application != null) {
            application.registerActivityLifecycleCallbacks(new ScreenSnapshot(packageName, userId));
        }
    }

    public static File file(Context context, int userId, String packageName, String ext) {
        File dir = new File(context.getFilesDir(), "snapshots");
        dir.mkdirs();
        return new File(dir, userId + "_" + packageName + "." + ext);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            capture();
            handler.postDelayed(this, 2000);
        }
    };

    private void capture() {
        if (current == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try {
            View root = current.getWindow().getDecorView();
            if (root.getWidth() <= 0 || root.getHeight() <= 0) return;
            final Bitmap bitmap = Bitmap.createBitmap(320,
                    Math.max(1, 320 * root.getHeight() / root.getWidth()), Bitmap.Config.ARGB_8888);
            PixelCopy.OnPixelCopyFinishedListener done = result -> {
                if (result == PixelCopy.SUCCESS) save(bitmap);
            };
            SurfaceView surface = findSurface(root);
            if (surface != null && surface.getHolder().getSurface().isValid()) {
                PixelCopy.request(surface, bitmap, done, handler);
            } else {
                PixelCopy.request(current.getWindow(), bitmap, done, handler);
            }
        } catch (Throwable ignored) {
        }
    }

    private static SurfaceView findSurface(View view) {
        if (view instanceof SurfaceView) return (SurfaceView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                SurfaceView found = findSurface(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void save(Bitmap bitmap) {
        try (FileOutputStream out = new FileOutputStream(
                file(BlackBoxCore.getContext(), userId, packageName, "jpg"))) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onActivityResumed(Activity activity) {
        current = activity;
        try (FileOutputStream out = new FileOutputStream(
                file(BlackBoxCore.getContext(), userId, packageName, "pid"))) {
            out.write(String.valueOf(Process.myPid()).getBytes());
        } catch (Throwable ignored) {
        }
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
    }

    @Override
    public void onActivityPaused(Activity activity) {
        if (current == activity) {
            handler.removeCallbacks(tick);
            current = null;
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
