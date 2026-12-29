package way.swill.dodge;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

public class DodgeService extends AccessibilityService {

    // Разрешение экрана 1600x720 (ландшафт)
    static final int SCREEN_W = 1600;
    static final int SCREEN_H = 720;

    // Джойстик движения (левый нижний угол)
    static final int MOVE_CX = 250;
    static final int MOVE_CY = 520;
    static final int MOVE_DIST = 120;

    // Кнопка/стик атаки (правый нижний угол)
    static final int AIM_CX = 1100;
    static final int AIM_CY = 520;
    static final int AIM_DIST = 120;

    static final long LOOP_MS = 80;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (BotState.enabled) {
                Bitmap img = ScreenCaptureService.LAST_FRAME.get();
                if (img != null) process(img);
            }
            handler.postDelayed(this, LOOP_MS);
        }
    };

    void process(Bitmap img) {
        int w = img.getWidth();
        int h = img.getHeight();

        // Исключаем нижнюю полосу с UI
        int uiTop = (int) (h * 0.80);

        int px = w / 2;
        int py = (int) (h * 0.55);

        int bestX = -1, bestY = -1, bestD = Integer.MAX_VALUE;
        int enemyX = -1, enemyY = -1, enemyD = Integer.MAX_VALUE;

        for (int y = 0; y < uiTop; y += 3) {
            for (int x = 0; x < w; x += 3) {
                int c = img.getPixel(x, y);
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;

                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                int sat = max - min;

                // насыщенный яркий цвет = снаряд/индикатор/враг
                if (sat < 110 || max < 150) continue;

                int d = (x - px) * (x - px) + (y - py) * (y - py);

                if (d < bestD) {
                    bestD = d;
                    bestX = x;
                    bestY = y;
                }

                if (y < (int) (h * 0.55) && d < enemyD) {
                    enemyD = d;
                    enemyX = x;
                    enemyY = y;
                }
            }
        }

        // Автоуклонение
        if (bestX >= 0) {
            double dx = px - bestX;
            double dy = py - bestY;
            double len = Math.hypot(dx, dy);
            if (len < 1) len = 1;

            float ex = (float) (MOVE_CX + (dx / len) * MOVE_DIST);
            float ey = (float) (MOVE_CY + (dy / len) * MOVE_DIST);

            Path p = new Path();
            p.moveTo(MOVE_CX, MOVE_CY);
            p.lineTo(ex, ey);

            GestureDescription.StrokeDescription stroke =
                    new GestureDescription.StrokeDescription(p, 0, 60);
            GestureDescription gd = new GestureDescription.Builder()
                    .addStroke(stroke)
                    .build();
            dispatchGesture(gd, null, null);
        }

        // Аимбот
        if (enemyX >= 0) {
            double dx = enemyX - AIM_CX;
            double dy = enemyY - AIM_CY;
            double len = Math.hypot(dx, dy);
            if (len < 1) len = 1;

            float ex = (float) (AIM_CX + (dx / len) * AIM_DIST);
            float ey = (float) (AIM_CY + (dy / len) * AIM_DIST);

            Path p = new Path();
            p.moveTo(AIM_CX, AIM_CY);
            p.lineTo(ex, ey);

            GestureDescription.StrokeDescription stroke =
                    new GestureDescription.StrokeDescription(p, 0, 40);
            GestureDescription gd = new GestureDescription.Builder()
                    .addStroke(stroke)
                    .build();
            dispatchGesture(gd, null, null);
        }
    }

    @Override
    public void onServiceConnected() {
        running = true;
        handler.post(loop);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
