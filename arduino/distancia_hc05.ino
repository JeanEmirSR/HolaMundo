// Practica C - Sensor de distancia (GH-311 o similar / HC-SR04) via Bluetooth HC-05
// Bluetooth intacto: RX=10 <- TX HC-05 | TX=11 -> RX HC-05 (divisor 1k/2k)
// Envia SOLO el numero por linea: la App le agrega " cm"
#include <SoftwareSerial.h>
SoftwareSerial BT(10, 11);
const int TRIG = 2;   // TRIG del sensor
const int ECHO = 3;   // ECHO del sensor
long duracion;
int distancia;

void setup() {
  pinMode(TRIG, OUTPUT);
  pinMode(ECHO, INPUT);
  BT.begin(9600);
  Serial.begin(9600);
  Serial.println("Lector de distancias listo");
}

void loop() {
  digitalWrite(TRIG, LOW);
  delayMicroseconds(2);
  digitalWrite(TRIG, HIGH);
  delayMicroseconds(10);
  digitalWrite(TRIG, LOW);
  duracion = pulseIn(ECHO, HIGH, 30000);
  distancia = duracion * 0.034 / 2;
  if (distancia > 0 && distancia <= 400) {
    BT.println(distancia);          // Solo el numero: la App muestra "X cm"
    Serial.print("Distancia: ");
    Serial.print(distancia);
    Serial.println(" cm");
  } else {
    BT.println(0);                  // Fuera de rango
  }
  delay(1000);
}
