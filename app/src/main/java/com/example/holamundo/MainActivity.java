package com.example.holamundo;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.io.OutputStream;
import java.util.UUID;

/*
 * Practica: control de LED via Bluetooth (modulo HC-05).
 * Autores: SANCHEZ REYER JEAN EMIR / SANLUIS GONZALEZ JAHIR
 * Descripcion: app cliente Bluetooth. Busca el HC-05 entre los
 * dispositivos emparejados, se conecta por SPP y envia los comandos
 * '1' (encender LED) y '0' (apagar LED) al Arduino.
 */
public class MainActivity extends AppCompatActivity {

    // Nombre del modulo Bluetooth y UUID del perfil serie (SPP)
    private static final String NOMBRE_DISPOSITIVO = "HC-05";
    private static final UUID UUID_SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    BluetoothAdapter adaptador;
    BluetoothSocket socket;
    OutputStream salida;
    TextView lblEstado;
    Button btnConectar, btnEncender, btnApagar, btnDesconectar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Referencias a los controles del XML
        lblEstado = findViewById(R.id.lblEstado);
        btnConectar = findViewById(R.id.btnConectar);
        btnEncender = findViewById(R.id.btnEncender);
        btnApagar = findViewById(R.id.btnApagar);
        btnDesconectar = findViewById(R.id.btnDesconectar);

        // Al inicio solo se puede conectar
        btnEncender.setEnabled(false);
        btnApagar.setEnabled(false);
        btnDesconectar.setEnabled(false);

        btnConectar.setOnClickListener(v -> conectar());
        btnEncender.setOnClickListener(v -> enviar('1'));
        btnApagar.setOnClickListener(v -> enviar('0'));
        btnDesconectar.setOnClickListener(v -> desconectar());
    }

    // Verifica el permiso Bluetooth segun la version de Android
    private boolean tienePermisos() {
        if (Build.VERSION.SDK_INT >= 31) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED;
    }

    // Solicita los permisos necesarios al usuario
    private void pedirPermisos() {
        if (Build.VERSION.SDK_INT >= 31) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, 1);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN}, 1);
        }
    }

    // Busca el HC-05 emparejado y abre la conexion SPP en un hilo aparte
    private void conectar() {
        if (!tienePermisos()) { pedirPermisos(); return; }
        if (adaptador == null || !adaptador.isEnabled()) {
            lblEstado.setText("Bluetooth desactivado");
            return;
        }
        BluetoothDevice objetivo = null;
        for (BluetoothDevice d : adaptador.getBondedDevices()) {
            if (d.getName() != null && d.getName().contains(NOMBRE_DISPOSITIVO)) { objetivo = d; break; }
        }
        if (objetivo == null) {
            lblEstado.setText("HC-05 no encontrado. Emparejalo primero.");
            return;
        }
        final BluetoothDevice dev = objetivo;
        lblEstado.setText("Conectando a " + NOMBRE_DISPOSITIVO + "...");
        new Thread(() -> {
            try {
                socket = dev.createRfcommSocketToServiceRecord(UUID_SPP);
                adaptador.cancelDiscovery();
                socket.connect();
                salida = socket.getOutputStream();
                runOnUiThread(() -> {
                    lblEstado.setText("Conectado a " + NOMBRE_DISPOSITIVO);
                    btnEncender.setEnabled(true);
                    btnApagar.setEnabled(true);
                    btnDesconectar.setEnabled(true);
                    btnConectar.setEnabled(false);
                    Toast.makeText(this, "Conexion exitosa", Toast.LENGTH_SHORT).show();
                });
            } catch (IOException e) {
                final String err = e.getMessage();
                runOnUiThread(() -> lblEstado.setText("Error de conexion: " + err));
                try { socket.close(); } catch (Exception ex) { }
            }
        }).start();
    }

    // Envia un caracter ('1' o '0') al HC-05 en un hilo aparte
    private void enviar(char comando) {
        new Thread(() -> {
            try {
                if (salida != null) {
                    salida.write(comando);
                    salida.flush();
                    final String msg = (comando == '1') ? "LED encendido" : "LED apagado";
                    runOnUiThread(() -> lblEstado.setText(msg));
                }
            } catch (IOException e) {
                final String err = e.getMessage();
                runOnUiThread(() -> lblEstado.setText("Error al enviar: " + err));
            }
        }).start();
    }

    // Cierra el socket y regresa la interfaz al estado inicial
    private void desconectar() {
        try { if (socket != null) socket.close(); } catch (IOException e) { }
        salida = null;
        socket = null;
        lblEstado.setText("Desconectado");
        btnEncender.setEnabled(false);
        btnApagar.setEnabled(false);
        btnDesconectar.setEnabled(false);
        btnConectar.setEnabled(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { if (socket != null) socket.close(); } catch (IOException e) { }
    }
}