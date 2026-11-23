package com.example.arduinoblue;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class CameraActivity extends AppCompatActivity {

    private ImageView img;
    private EditText url;
    private volatile boolean activo = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout lay = new LinearLayout(this);
        lay.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * getResources().getDisplayMetrics().density);
        lay.setPadding(p, p, p, p);
        url = new EditText(this);
        url.setHint("URL de la camara: http://IP:8080/?action=stream");
        lay.addView(url);
        img = new ImageView(this);
        img.setBackgroundColor(0xFF000000);
        lay.addView(img, new LinearLayout.LayoutParams(-1, 0, 1));
        Button btnVer = new Button(this);
        btnVer.setText("Ver Camara");
        lay.addView(btnVer);
        Button btnVolver = new Button(this);
        btnVolver.setText("Volver");
        lay.addView(btnVolver);
        setContentView(lay);
        url.setText(getSharedPreferences("cam", 0).getString("url", "http://192.168.4.1:8080/?action=stream"));
        btnVer.setOnClickListener(v -> {
            if (activo) { activo = false; btnVer.setText("Ver Camara"); }
            else { activo = true; btnVer.setText("Detener"); stream(btnVer); }
        });
        btnVolver.setOnClickListener(v -> finish());
    }

    private void stream(Button btn) {
        String u = url.getText().toString().trim();
        getSharedPreferences("cam", 0).edit().putString("url", u).apply();
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(10000);
                InputStream is = c.getInputStream();
                ByteArrayOutputStream fr = new ByteArrayOutputStream();
                int prev = -1, cur;
                boolean enFrame = false;
                while (activo && (cur = is.read()) != -1) {
                    if (!enFrame) {
                        if (prev == 0xFF && cur == 0xD8) {
                            enFrame = true; fr.reset(); fr.write(prev); fr.write(cur);
                        }
                    } else {
                        fr.write(cur);
                        if (prev == 0xFF && cur == 0xD9) {
                            byte[] d = fr.toByteArray();
                            Bitmap bm = BitmapFactory.decodeByteArray(d, 0, d.length);
                            if (bm != null) runOnUiThread(() -> img.setImageBitmap(bm));
                            enFrame = false;
                        }
                    }
                    prev = cur;
                }
                is.close();
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error de stream: " + e.getMessage(), 1).show());
            }
            runOnUiThread(() -> { activo = false; btn.setText("Ver Camara"); });
        }).start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        activo = false;
    }
}