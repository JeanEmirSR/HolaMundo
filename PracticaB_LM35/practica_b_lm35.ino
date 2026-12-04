/* ============================================
   PRACTICA B: Sensor de temperatura LM35
   Arduino UNO + HC-05 -> App Android
   ============================================ */
#include <SoftwareSerial.h>

SoftwareSerial bluetooth(10, 11);   // RX=10, TX=11 (RX via divisor 1k/2k)
const int LM35_PIN = A0;            // LM35: patita central a A0
float temperatura = 0.0;

void setup() {
  Serial.begin(9600);               // Depuracion por monitor
  bluetooth.begin(9600);            // HC-05 a 9600 baudios
  analogReference(DEFAULT);         // Referencia 5V
}

void loop() {
  // 1. Leer el LM35 (10 mV por cada grado Celsius)
  int lectura = analogRead(LM35_PIN);
  float milivoltios = lectura * (5000.0 / 1023.0);
  temperatura = milivoltios / 10.0;

  // 2. Enviar la lectura por Bluetooth (una linea por segundo)
  bluetooth.print(temperatura, 1);
  bluetooth.print("\n");

  // 3. Eco de depuracion
  Serial.print("Temperatura: ");
  Serial.print(temperatura, 1);
  Serial.println(" C");

  delay(1000);
}
