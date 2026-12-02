
package com.example.lentesinteligentes

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ConexionMQTT(
    private val alRecibirEstado: (String) -> Unit,
    private val alCambiarConexion: (Boolean) -> Unit
) {

    private val servidor = BuildConfig.MQTT_URL
    private val topico = BuildConfig.MQTT_TOPIC

    private var cliente: MqttClient? = null

    private var reconexion: ScheduledExecutorService? = null

    private val activa = AtomicBoolean(false)
    private val conectado = AtomicBoolean(false)

    @Synchronized
    fun conectar() {

        if (activa.get()) return

        activa.set(true)

        try {

            val id = MqttClient.generateClientId()

            cliente = MqttClient(
                servidor,
                id,
                MemoryPersistence()
            )

            cliente?.setCallback(object : MqttCallback {

                override fun connectionLost(cause: Throwable?) {

                    conectado.set(false)
                    alCambiarConexion(false)

                    println("Conexión MQTT perdida")

                    // El executor intentará reconectar
                }

                override fun messageArrived(
                    topic: String?,
                    message: MqttMessage?
                ) {

                    val estado = message?.payload
                        ?.toString(Charsets.UTF_8)
                        ?.trim()

                    if (!estado.isNullOrEmpty()) {
                        alRecibirEstado(estado)
                    }
                }

                override fun deliveryComplete(
                    token: IMqttDeliveryToken?
                ) {
                }
            })

            iniciarReconexion()

        } catch (e: Exception) {

            conectado.set(false)
            alCambiarConexion(false)

            println("Error MQTT: ${e.message}")

            iniciarReconexion()
        }
    }

    private fun iniciarReconexion() {

        if (reconexion != null) return

        reconexion = Executors.newSingleThreadScheduledExecutor()

        reconexion?.scheduleWithFixedDelay(
            {
                if (activa.get() &&
                    !conectado.get()
                ) {
                    intentarConectar()
                }
            },
            0,
            5,
            TimeUnit.SECONDS
        )
    }

    @Synchronized
    private fun intentarConectar() {

        if (!activa.get()) return

        try {

            val mqtt = cliente ?: return

            val opciones = MqttConnectOptions().apply {

                isCleanSession = true
                connectionTimeout = 10
                keepAliveInterval = 30
                isHttpsHostnameVerificationEnabled = true
                if (BuildConfig.MQTT_USERNAME.isNotEmpty()) {
                    userName = BuildConfig.MQTT_USERNAME
                    password = BuildConfig.MQTT_PASSWORD.toCharArray()
                }
            }

            if (!mqtt.isConnected) mqtt.connect(opciones)

            alCambiarConexion(true)
            mqtt.subscribe(topico, 1)
            conectado.set(mqtt.isConnected)

            println("Conectado a MQTT y escuchando estados")

        } catch (e: Exception) {

            conectado.set(false)
            alCambiarConexion(false)

            println("No se pudo conectar a MQTT: ${e.message}")
        }
    }

    @Synchronized
    fun desconectar() {

        activa.set(false)

        reconexion?.shutdownNow()
        reconexion = null

        try {

            cliente?.let { mqtt ->

                if (mqtt.isConnected) {
                    mqtt.disconnect()
                }

                mqtt.close()
            }

            cliente = null

            conectado.set(false)
            alCambiarConexion(false)

            println("MQTT desconectado")

        } catch (e: Exception) {

            println("Error al desconectar: ${e.message}")
        }
    }
}
