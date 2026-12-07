package com.example.holamundo;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    // UUID estandar del perfil serial SPP (compatible con HC-05)
    private static final UUID MY_UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    // MAC del modulo HC-05
    private static final String DEVICE_ADDRESS = "00:25:10:00:2B:2A";
    private static final int REQ_PERMISO_BT = 1;
    private static final int REQ_ACTIVAR_BT = 2;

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
        btnConectar.setOnClickListener(v -> iniciarConexion());
    }

    // Flujo corregido: adaptador -> permiso (Android 12+) -> BT encendido -> conectar
    private void iniciarConexion() {
        if (bluetoothAdapter == null) {
            txtEstado.setText("Estado: Bluetooth no disponible");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            txtEstado.setText("Estado: Acepta el permiso Bluetooth");
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, REQ_PERMISO_BT);
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            txtEstado.setText("Estado: Encendiendo Bluetooth...");
            startActivityForResult(
                new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ACTIVAR_BT);
            return;
        }
        conectar();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISO_BT) {
            if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                iniciarConexion(); // Permiso concedido: reintentar flujo
            } else {
                txtEstado.setText("Estado: Permiso Bluetooth denegado");
                Toast.makeText(this,
                    "Concede el permiso Bluetooth en Ajustes > Aplicaciones",
                    Toast.LENGTH_LONG).show();
                // Si marco "no volver a preguntar", abrir ajustes de la app
                if (!ActivityCompat.shouldShowRequestPermissionRationale(
                        this, Manifest.permission.BLUETOOTH_CONNECT)) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
                }
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
            @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ACTIVAR_BT) {
            if (resultCode == RESULT_OK && bluetoothAdapter.isEnabled()) {
                conectar();
            } else {
                txtEstado.setText("Estado: Bluetooth apagado");
            }
        }
    }

    private void conectar() {
        txtEstado.setText("Estado: Conectando...");
        new Thread(() -> {
            try {
                BluetoothDevice dispositivo = null;
                if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    for (BluetoothDevice d : bluetoothAdapter.getBondedDevices()) {
                        String nom = d.getName() == null ? "" : d.getName().toUpperCase();
                        if (nom.contains("HC")) { dispositivo = d; break; }
                    }
                    if (dispositivo == null) {
                        java.util.Set<BluetoothDevice> vinc = bluetoothAdapter.getBondedDevices();
                        if (!vinc.isEmpty()) dispositivo = vinc.iterator().next();
                    }
                }
                if (dispositivo == null) {
                    runOnUiThread(() ->
                        txtEstado.setText("Estado: Empareja el HC-05 en Ajustes Bluetooth (PIN 1234 o 0000)"));
                    return;
                }
                if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) bluetoothAdapter.cancelDiscovery();
                BluetoothSocket socket = null;
                IOException ultimoError = null;
                // Fix "read failed ret -1": el HC-05 falla con socket seguro.
                // Estrategia: insecure SPP -> reflection canal 1 -> 3 reintentos
                for (int intento = 0; intento < 3 && socket == null; intento++) {
                    try {
                        socket = dispositivo.createInsecureRfcommSocketToServiceRecord(MY_UUID);
                        socket.connect();
                    } catch (IOException eA) {
                        ultimoError = eA;
                        try { socket.close(); } catch (Exception ignored) { }
                        socket = null;
                        try {
                            java.lang.reflect.Method m = dispositivo.getClass()
                                .getMethod("createRfcommSocket", int.class);
                            BluetoothSocket s2 = (BluetoothSocket) m.invoke(dispositivo, 1);
                            s2.connect();
                            socket = s2;
                        } catch (Exception eB) {
                            // Reflection fallo: se conserva el error original
                        }
                        if (socket == null) Thread.sleep(600);
                    }
                }
                if (socket == null) throw (ultimoError != null ? ultimoError : new IOException("No se pudo conectar"));
                bluetoothSocket = socket;
                conectado = true;
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Conectado"));
                leerDatos(socket.getInputStream());
            } catch (SecurityException se) {
                // Permiso revocado o no concedido: NO crashea la app
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Permiso Bluetooth denegado"));
            } catch (IOException e) {
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Error conexion: " + e.getMessage()));
            } catch (Exception ex) {
                runOnUiThread(() ->
                    txtEstado.setText("Estado: Error inesperado"));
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
