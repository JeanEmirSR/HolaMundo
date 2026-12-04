package com.example.holamundo;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    // UUID estandar del perfil serial SPP (compatible con HC-05)
    private static final UUID MY_UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    // MAC del modulo HC-05
    private static final String DEVICE_ADDRESS = "00:25:10:00:2B:2A";

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket bluetoothSocket;
    private volatile boolean conectado = false;
    private TextView txtTemperatura, txtEstado;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        txtTemperatura = findViewById(R.id.txtTemperatura);
        txtEstado      = findViewById(R.id.txtEstado);
        Button btnConectar = findViewById(R.id.btnConectar);

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        btnConectar.setOnClickListener(v -> verificarPermisoYConectar());
    }

    private void verificarPermisoYConectar() {
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            ActivityCompat.checkSelfPermission(this,
                Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1);
            return;
        }
        conectar();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        if (requestCode == 1 && grantResults.length > 0 &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            conectar();
        }
    }

    private void conectar() {
        new Thread(() -> {
            try {
                BluetoothDevice dispositivo =
                    bluetoothAdapter.getRemoteDevice(DEVICE_ADDRESS);
                BluetoothSocket socket =
                    dispositivo.createRfcommSocketToServiceRecord(MY_UUID);
                bluetoothAdapter.cancelDiscovery();
                socket.connect();          // Bloquea hasta conectar
                bluetoothSocket = socket;
                conectado = true;
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Conectado"));
                leerDatos(socket.getInputStream());
            } catch (IOException e) {
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Error de conexion"));
            }
        }).start();
    }

    // Lee lineas ("25.4\n") que llegan del Arduino y las muestra
    private void leerDatos(InputStream entrada) {
        byte[] buffer = new byte[64];
        StringBuilder acumulado = new StringBuilder();
        while (conectado) {
            try {
                int bytes = entrada.read(buffer);
                if (bytes > 0) {
                    acumulado.append(new String(buffer, 0, bytes));
                    int fin;
                    while ((fin = acumulado.indexOf("\n")) != -1) {
                        String linea =
                            acumulado.substring(0, fin).trim();
                        acumulado.delete(0, fin + 1);
                        String lectura = linea;
                        handler.post(() ->
                            txtTemperatura.setText(lectura + " °C"));
                    }
                }
            } catch (IOException e) {
                conectado = false;
                handler.post(() ->
                    txtEstado.setText("Estado: Desconectado"));
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        conectado = false;
        try {
            if (bluetoothSocket != null) bluetoothSocket.close();
        } catch (IOException ignored) { }
    }
}
