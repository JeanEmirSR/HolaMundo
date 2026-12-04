// Practica B - Unidad 4: LED interno (pin 13) via Bluetooth HC-05
// La app Android envia '1' (ON) / '0' (OFF) por Serial Bluetooth
#include <SoftwareSerial.h>
SoftwareSerial BT(10, 11); // RX=10 <- TX HC-05 | TX=11 -> RX HC-05 (divisor 1k/2k)
const int LED = 13;
char c;

void setup() {
  pinMode(LED, OUTPUT);
  BT.begin(9600);
  Serial.begin(9600);
  Serial.println("Listo: envie 1 = ON, 0 = OFF");
}

void loop() {
  if (BT.available()) {
    c = BT.read();
    if (c == '1') { digitalWrite(LED, HIGH); Serial.println("LED ON"); }
    if (c == '0') { digitalWrite(LED, LOW);  Serial.println("LED OFF"); }
  }
}
