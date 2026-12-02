#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <PubSubClient.h>
#include "mqtt_config.h"

const int boton = 18;
const int buzzer = 25;
const int ledRojo = 26;
const int ledVibracion = 27;

WiFiClientSecure red;
PubSubClient mqtt(red);
const char* estadoActual = "NORMAL";
bool pendiente = true;
bool detectando = false;
unsigned long inicio = 0;
unsigned long proximaConexion = 0;
unsigned long proximoEnvio = 0;

void actualizarEstado() {
  const unsigned long ahora = millis();
  const bool presionado = digitalRead(boton) == LOW;
  if (presionado && !detectando) inicio = ahora;
  detectando = presionado;

  const unsigned long tiempo = presionado ? ahora - inicio : 0;
  const char* nuevo = tiempo >= 5000 ? "ALERTA" :
                     tiempo >= 2000 ? "PRECAUCION" : "NORMAL";
  if (strcmp(nuevo, estadoActual) != 0) {
    estadoActual = nuevo;
    pendiente = true;
    proximoEnvio = ahora;
  }
  digitalWrite(ledVibracion, tiempo >= 2000 ? HIGH : LOW);
  digitalWrite(ledRojo, tiempo >= 5000 ? HIGH : LOW);
  if (tiempo >= 5000) tone(buzzer, 1000);
  else noTone(buzzer);
}

void atenderSerial() {
  static char comando[20];
  static size_t longitud = 0;
  static bool desbordado = false;
  while (Serial.available()) {
    const char caracter = Serial.read();
    if (caracter == '\r') continue;
    if (caracter != '\n') {
      if (longitud < sizeof(comando) - 1) comando[longitud++] = caracter;
      else desbordado = true;
      continue;
    }
    comando[longitud] = '\0';
    if (!desbordado && strcmp(comando, "ESTADO") == 0) {
      Serial.print("ESTADO: ");
      Serial.println(estadoActual);
    } else if (!desbordado && strcmp(comando, "PING") == 0) {
      Serial.println("PONG");
    } else {
      Serial.println("ERROR: comando desconocido");
    }
    longitud = 0;
    desbordado = false;
  }
}

void publicarEstado() {
  const unsigned long ahora = millis();
  if (WiFi.status() != WL_CONNECTED) {
    if (static_cast<int32_t>(ahora - proximaConexion) >= 0) {
      proximaConexion = ahora + 5000;
      WiFi.reconnect();
    }
    return;
  }

  if (!mqtt.connected()) {
    if (static_cast<int32_t>(ahora - proximaConexion) < 0) return;
    proximaConexion = ahora + 5000;
    // Se necesita la hora real para validar el certificado del broker.
    if (time(nullptr) < 1700000000) return;

    char id[30];
    snprintf(id, sizeof(id), "lentes-%04x%08lx-%04x",
             static_cast<unsigned>(ESP.getEfuseMac() >> 32),
             static_cast<unsigned long>(ESP.getEfuseMac()),
             static_cast<unsigned>(esp_random() & 0xFFFF));
    if (!mqtt.connect(id, MQTT_USERNAME, MQTT_PASSWORD)) return;
    Serial.println("MQTT conectado con TLS");
    pendiente = true;
    proximoEnvio = millis();
    return;
  }

  if (!mqtt.loop() || !pendiente) return;
  if (static_cast<int32_t>(ahora - proximoEnvio) < 0) return;
  if (mqtt.publish(MQTT_TOPIC, estadoActual, true)) {
    pendiente = false;
    Serial.print("ESTADO ENVIADO: ");
    Serial.println(estadoActual);
  } else {
    proximoEnvio = ahora + 1000;
    Serial.println("ERROR MQTT: estado pendiente de reintento");
  }
}

void setup() {
  Serial.begin(115200);
  pinMode(boton, INPUT_PULLUP);
  pinMode(buzzer, OUTPUT);
  pinMode(ledRojo, OUTPUT);
  pinMode(ledVibracion, OUTPUT);
  WiFi.mode(WIFI_STA);
  WiFi.begin("Wokwi-GUEST", "", 6);
  configTime(0, 0, "pool.ntp.org");
  red.setCACert(MQTT_CA_CERT);
  red.setHandshakeTimeout(2);
  mqtt.setServer(MQTT_HOST, MQTT_PORT);
  mqtt.setSocketTimeout(2);
}

void loop() {
  actualizarEstado();
  atenderSerial();
  publicarEstado();
}
