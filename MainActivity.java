package com.example.arduinoblue;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.io.IOException;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final String DEVICE_ADDRESS = "00:25:10:00:2B:2A";
    private static final int REQUEST_BLUETOOTH_CONNECT = 101;

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket bluetoothSocket;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnConectar = findViewById(R.id.btnConectar);
        Button btnAdelante = findViewById(R.id.btnAdelante);
        Button btnAtras = findViewById(R.id.btnAtras);
        Button btnIzquierda = findViewById(R.id.btnIzquierda);
        Button btnDerecha = findViewById(R.id.btnDerecha);
        Button btnAlto = findViewById(R.id.btnAlto);

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        btnConectar.setOnClickListener(v -> verificarPermisoYConectar());
        btnAdelante.setOnClickListener(v -> enviarComando("F"));
        btnAtras.setOnClickListener(v -> enviarComando("B"));
        btnIzquierda.setOnClickListener(v -> enviarComando("L"));
        btnDerecha.setOnClickListener(v -> enviarComando("R"));
        btnAlto.setOnClickListener(v -> enviarComando("S"));
    }

    private void verificarPermisoYConectar() {
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Este dispositivo no soporta Bluetooth", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Activa el Bluetooth del telefono primero", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.BLUETOOTH_CONNECT},
                        REQUEST_BLUETOOTH_CONNECT);
                return;
            }
        }
        conectarBluetooth();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH_CONNECT) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                conectarBluetooth();
            } else {
                Toast.makeText(this, "Permiso de Bluetooth denegado", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void conectarBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Falta permiso BLUETOOTH_CONNECT", Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(() -> {
            BluetoothSocket socket = null;
            try {
                if (bluetoothSocket != null) {
                    bluetoothSocket.close();
                    bluetoothSocket = null;
                }

                BluetoothDevice device = bluetoothAdapter.getRemoteDevice(DEVICE_ADDRESS);

                socket = device.createInsecureRfcommSocketToServiceRecord(MY_UUID);
                socket.connect();
                bluetoothSocket = socket;

                runOnUiThread(() -> Toast.makeText(this, "¡Conectado al HC-05!", Toast.LENGTH_SHORT).show());
            } catch (IOException primaryError) {
                try {
                    if (socket != null) socket.close();
                } catch (IOException ignored) { }

                try {
                    BluetoothDevice device = bluetoothAdapter.getRemoteDevice(DEVICE_ADDRESS);
                    java.lang.reflect.Method fallbackMethod = device.getClass()
                            .getMethod("createInsecureRfcommSocket", int.class);
                    BluetoothSocket fallbackSocket = (BluetoothSocket) fallbackMethod.invoke(device, 1);
                    fallbackSocket.connect();
                    bluetoothSocket = fallbackSocket;

                    runOnUiThread(() -> Toast.makeText(this, "¡Conectado al HC-05!", Toast.LENGTH_SHORT).show());
                } catch (Exception fallbackError) {
                    try {
                        if (socket != null) socket.close();
                    } catch (IOException ignored) { }
                    bluetoothSocket = null;

                    String detalle = fallbackError.getLocalizedMessage() != null
                            ? fallbackError.getLocalizedMessage()
                            : (primaryError.getLocalizedMessage() != null
                                    ? primaryError.getLocalizedMessage()
                                    : "Error desconocido");
                    String msg = "Error de conexion: " + detalle;
                    runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
                }
            } catch (SecurityException e) {
                runOnUiThread(() -> Toast.makeText(this, "Error de permisos Bluetooth", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void enviarComando(String comando) {
        BluetoothSocket socket = bluetoothSocket;
        if (socket == null || !socket.isConnected()) {
            Toast.makeText(this, "Primero presiona Conectar", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            socket.getOutputStream().write(comando.getBytes());
            Toast.makeText(this, "Enviado: " + comando, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, "Error al enviar comando. ¿Estás conectado?", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (bluetoothSocket != null) bluetoothSocket.close();
        } catch (IOException ignored) { }
        bluetoothSocket = null;
    }
}
