package way.swill.dodge;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private TextView status;
    private Button toggle;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(40, 80, 40, 40);

        status = new TextView(this);
        status.setText("Бот: ВЫКЛ");
        status.setTextSize(20);

        toggle = new Button(this);
        toggle.setText("ВКЛЮЧИТЬ");
        toggle.setOnClickListener(v -> {
            BotState.enabled = !BotState.enabled;
            toggle.setText(BotState.enabled ? "ВЫКЛЮЧИТЬ" : "ВКЛЮЧИТЬ");
            status.setText("Бот: " + (BotState.enabled ? "ВКЛ" : "ВЫКЛ"));
        });

        Button perm = new Button(this);
        perm.setText("1. Включить Accessibility (DodgeService)");
        perm.setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        Button cap = new Button(this);
        cap.setText("2. Разрешить захват экрана");
        cap.setOnClickListener(v -> {
            MediaProjectionManager mgr =
                    (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            startActivityForResult(mgr.createScreenCaptureIntent(), 100);
        });

        ll.addView(status);
        ll.addView(toggle);
        ll.addView(perm);
        ll.addView(cap);
        setContentView(ll);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 100 && res == RESULT_OK) {
            Intent i = new Intent(this, ScreenCaptureService.class);
            i.putExtra("code", res);
            i.putExtra("data", data);
            startForegroundService(i);
            Toast.makeText(this, "Захват запущен", Toast.LENGTH_SHORT).show();
        }
    }
}
