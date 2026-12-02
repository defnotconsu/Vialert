#pragma once
// Copia este archivo como mqtt_config.h en tu proyecto privado de Wokwi.
constexpr char MQTT_HOST[] = "HOST_DE_TU_BROKER";
constexpr int MQTT_PORT = 8883;
constexpr char MQTT_TOPIC[] = "lentesinteligentes/demo/estado_7f3a";
constexpr char MQTT_USERNAME[] = "USUARIO_PUBLICADOR";
constexpr char MQTT_PASSWORD[] = "CONTRASENA_PUBLICADOR";
constexpr char MQTT_CA_CERT[] = R"PEM(
-----BEGIN CERTIFICATE-----
PEGA_EL_CERTIFICADO_CA_DEL_BROKER
-----END CERTIFICATE-----
)PEM";
