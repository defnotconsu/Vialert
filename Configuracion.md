# Configuración de LentesInteligentes

## MQTT

Para el broker privado, crea dos cuentas con permisos para un único tópico. La del ESP32 puede publicar. La de Android solo puede suscribirse. Configura la URL TLS y el mismo tópico en ambas partes.

En el archivo de usuario de Gradle (%USERPROFILE%\.gradle\gradle.properties), usa estas propiedades:

    lentesMqttUrl=ssl://HOST_DEL_BROKER:8883
    lentesMqttTopic=TU_TOPICO
    lentesMqttUsername=USUARIO_SOLO_LECTURA
    lentesMqttPassword=CONTRASENA_SOLO_LECTURA

Sin estas propiedades, Android conserva el broker público por TLS para la demostración. Las credenciales de Android se incorporan al APK y pueden extraerse. Para esta práctica usa una cuenta de lectura limitada. Mantén privada la configuración de Wokwi y usa allí una cuenta distinta con permiso de publicación.

En una copia privada del proyecto de Wokwi, reemplaza el sketch y agrega mqtt_config.h a partir de mqtt_config.example.h. Completa el certificado CA del broker y los datos de publicación. Conserva el diagrama y la biblioteca PubSubClient del proyecto. El sketch utiliza la hora de red para validar el certificado.

## Firestore

Habilita Cloud Firestore en el proyecto de Firebase que Android ya usa. Integra firestore.rules con las reglas que tengas en ese proyecto. Prueba con el usuario autenticado y confirma que sus eventos aparezcan en usuarios/{uid}/estados. Firestore mantiene en cola sus propias escrituras al perder acceso al servidor. El historial local anterior conserva su formato y los registros anteriores permanecen en el teléfono.

## Prueba

1. Abre Android sin datos MQTT. Debe mostrar Sin datos.
2. Inicia Wokwi. Mantén presionado el botón entre 2 y 5 segundos y luego más de 5. Verifica PRECAUCIÓN y ALERTA. Al soltarlo debe volver a NORMAL.
3. Interrumpe la conexión y comprueba Desconectado. Restablece la conexión y verifica la nueva suscripción y la recepción del estado.
4. En el monitor serial de Wokwi envía PING y ESTADO, ambos terminados por salto de línea. Debes ver PONG y el estado actual. Para demostrar serial desde Android se requiere además un enlace serial y un cliente Android para ese enlace.
5. Verifica que Firestore confirme las escrituras que quedaron en cola. El ESP32 conserva el último estado pendiente de publicar en RAM. No conserva un historial de cada transición durante una caída ni sobrevive a un reinicio.
