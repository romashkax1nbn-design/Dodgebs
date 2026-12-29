package way.swill.dodge;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.util.DisplayMetrics;

import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicReference;

public class ScreenCaptureService extends Service {

    public static final AtomicReference<Bitmap> LAST_FRAME = new AtomicReference<>(null);

    private MediaProjection projection;
    private MediaProjection.Callback projectionCallback;
    private ImageReader reader;
    private VirtualDisplay vd;

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (i == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        int resultCode = i.getIntExtra("code", 0);
        Intent data = i.getParcelableExtra("data");

        // 1. Сначала уведомление и startForeground (в течение 5 секунд)
        Notification n = new Notification.Builder(this, "swill")
                .setContentTitle("SWILL Bot")
                .setContentText("Захват экрана активен")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(1, n);
        }

        // 2. Только теперь получаем MediaProjection
        if (data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        MediaProjectionManager mgr =
                (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = mgr.getMediaProjection(resultCode, data);

        if (projection == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        // 3. ОБЯЗАТЕЛЬНО регистрируем callback ДО createVirtualDisplay
        projectionCallback = new MediaProjection.Callback() {
            @Override
            public void onStop() {
                releaseResources();
                stopSelf();
            }
        };
        projection.registerCallback(projectionCallback, null);

        // 4. Создаём ImageReader и VirtualDisplay
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = dm.widthPixels;
        int h = dm.heightPixels;

        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(r -> {
            Image img = null;
            try {
                img = r.acquireLatestImage();
                if (img == null) return;
                Image.Plane plane = img.getPlanes()[0];
                ByteBuffer buf = plane.getBuffer();
                int pw = img.getWidth();
                int ph = img.getHeight();
                Bitmap bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
                bmp.copyPixelsFromBuffer(buf);
                LAST_FRAME.set(bmp);
            } catch (Exception ignored) {
            } finally {
                if (img != null) img.close();
            }
        }, null);

        vd = projection.createVirtualDisplay(
                "swill",
                w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.getSurface(),
                null,
                null
        );

        return START_STICKY;
    }

    private void releaseResources() {
        if (vd != null) {
            vd.release();
            vd = null;
        }
        if (reader != null) {
            reader.close();
            reader = null;
        }
        if (projection != null) {
            try {
                if (projectionCallback != null) {
                    projection.unregisterCallback(projectionCallback);
                }
            } catch (Exception ignored) {}
            projection.stop();
            projection = null;
        }
    }

    @Override
    public void onDestroy() {
        releaseResources();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
