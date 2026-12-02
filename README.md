# Vialert

Prototipo de lentes inteligentes que simula señales de somnolencia. El botón de Wokwi representa el cierre de los ojos. Al mantenerlo presionado, el circuito pasa a PRECAUCIÓN a los 2 segundos y a ALERTA a los 5 segundos. La app Android recibe el estado por MQTT y guarda los registros en Firestore.

## Ejecutar la app

1. Abre esta carpeta en Android Studio.
2. Agrega una app Android con el identificador `com.example.lentesinteligentes` a tu proyecto de Firebase y coloca su archivo `google-services.json` en `app/`.
3. Habilita Firebase Authentication con correo y contraseña y Google. Para Google, registra la huella SHA-1 de tu certificado de depuración y configura en `strings.xml` el ID de cliente web de tu proyecto.
4. Crea la base de datos Firestore predeterminada y aplica las reglas de `firestore.rules`.
5. Sincroniza Gradle y ejecuta la app en el teléfono o en un emulador e inicia sesión.

## Demostración

- [Circuito y simulador en Wokwi](https://wokwi.com/projects/482072397357024257).
- [Configuración de MQTT, Firestore y pruebas](Configuracion.md).
- El sketch de `wokwi/` es la variante preparada para un broker TLS configurable. Usa la plantilla de esa carpeta para configurar una copia privada del simulador.
