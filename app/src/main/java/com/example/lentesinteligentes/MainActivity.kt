
package com.example.lentesinteligentes

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.example.lentesinteligentes.ui.theme.LentesInteligentesTheme
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

private val Fondo = Color(0xFF101B2D)
private val Tarjeta = Color(0xFF1C2B40)
private val Celeste = Color(0xFF36D6E7)
private val Blanco = Color.White
private val Gris = Color(0xFFB5C3D1)

// Almacenamiento temporal local de mensajes MQTT
private fun guardarEstado(
    context: Context,
    estado: String
) {
    val preferencias = context.getSharedPreferences(
        "LentesInteligentes",
        Context.MODE_PRIVATE
    )

    val historial = preferencias.getString(
        "historial_estados",
        ""
    ) ?: ""

    val nuevoRegistro =
        "${System.currentTimeMillis()}|$estado"

    val registros = (historial.split("\n")
        .filter { it.isNotBlank() } + nuevoRegistro)
        .takeLast(50)

    preferencias.edit()
        .putString("ultimo_estado", estado)
        .putString("historial_estados", registros.joinToString("\n"))
        .apply()
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val googleOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val googleClient = GoogleSignIn.getClient(this, googleOptions)

        setContent {
            LentesInteligentesTheme {

                val auth = remember {
                    FirebaseAuth.getInstance()
                }

                var usuarioAutenticado by remember {
                    mutableStateOf(auth.currentUser != null)
                }

                var cerrandoSesion by remember { mutableStateOf(false) }

                if (cerrandoSesion) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (usuarioAutenticado) {
                    PantallaPrincipal(
                        alCerrarSesion = {
                            cerrandoSesion = true
                            auth.signOut()
                            googleClient.signOut().addOnCompleteListener { resultado ->
                                if (!resultado.isSuccessful) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "No se pudo limpiar la cuenta recordada por Google.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                usuarioAutenticado = false
                                cerrandoSesion = false
                            }
                        }
                    )
                } else {
                    PantallaLogin(
                        googleSignInClient = googleClient,
                        alIniciarSesion = {
                            usuarioAutenticado = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PantallaPrincipal(
    alCerrarSesion: () -> Unit
) {

    val context = LocalContext.current
    val usuarioId = remember { FirebaseAuth.getInstance().currentUser?.uid }
    var sincronizacion by remember { mutableStateOf("Sin registros nuevos") }

    val preferencias = remember(context) {
        context.getSharedPreferences(
            "LentesInteligentes",
            Context.MODE_PRIVATE
        )
    }

    var mqttConectado by remember {
        mutableStateOf(false)
    }

    var estadoConductor by remember { mutableStateOf<String?>(null) }
    var tuvoConexion by remember { mutableStateOf(false) }

    var ultimoEstadoGuardado by remember {
        mutableStateOf(
            preferencias.getString("ultimo_estado", "Ninguno")
                ?: "Ninguno"
        )
    }

    var cantidadRegistros by remember {
        mutableIntStateOf(
            preferencias.getString(
                "historial_estados",
                ""
            )?.split("\n")?.count { it.isNotBlank() } ?: 0
        )
    }

    val handler = remember {
        Handler(Looper.getMainLooper())
    }

    val conexion = remember {
        ConexionMQTT(
            alRecibirEstado = { nuevoEstado ->

                handler.post {

                    val estadoNormalizado = when (
                        nuevoEstado.trim().uppercase()
                    ) {
                        "PRECAUCION", "PRECAUCIÓN" ->
                            "PRECAUCIÓN"

                        "NORMAL" -> "NORMAL"
                        "ALERTA" -> "ALERTA"
                        else -> null
                    }

                    estadoConductor = estadoNormalizado
                    if (estadoNormalizado == null) return@post

                    // Guardar mensaje recibido por MQTT
                    guardarEstado(
                        context,
                        estadoNormalizado
                    )

                    if (usuarioId != null && FirebaseAuth.getInstance().currentUser?.uid == usuarioId) {
                        sincronizacion = "Pendiente de sincronizar"
                        FirebaseFirestore.getInstance()
                            .collection("usuarios").document(usuarioId)
                            .collection("estados").document()
                            .set(mapOf("estado" to estadoNormalizado, "fecha" to Timestamp.now()))
                            .addOnSuccessListener { sincronizacion = "Último envío confirmado" }
                            .addOnFailureListener { sincronizacion = "Error al sincronizar" }
                    }

                    ultimoEstadoGuardado = estadoNormalizado

                    cantidadRegistros =
                        preferencias.getString(
                            "historial_estados",
                            ""
                        )?.split("\n")
                            ?.count { it.isNotBlank() } ?: 0
                }
            },

            alCambiarConexion = { conectado ->

                handler.post {
                    mqttConectado = conectado
                    if (conectado) {
                        tuvoConexion = true
                    } else {
                        estadoConductor = null
                    }
                }
            }
        )
    }

    DisposableEffect(conexion) {

        val hiloConexion = Thread {
            conexion.conectar()
        }

        hiloConexion.start()

        onDispose {
            Thread {
                conexion.desconectar()
            }.start()
        }
    }

    val estado = when {
        !mqttConectado && tuvoConexion -> "Desconectado"
        !mqttConectado -> "Sin datos"
        else -> estadoConductor ?: "Sin datos"
    }

    val colorEstado = when (estado) {
        "NORMAL" -> Color(0xFF4CAF50)
        "PRECAUCIÓN" -> Color(0xFFFFB300)
        "ALERTA" -> Color(0xFFFF5252)
        else -> Gris
    }

    val vibracion = estado == "PRECAUCIÓN" || estado == "ALERTA"
    val alarma = estado == "ALERTA"

    Scaffold(
        containerColor = Fondo
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),

            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "👓 ${stringResource(R.string.app_name)}",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = Celeste
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Sistema de detección de somnolencia",
                fontSize = 14.sp,
                color = Gris
            )

            Spacer(modifier = Modifier.height(30.dp))

            // CONEXIÓN MQTT
            TarjetaSistema(titulo = "CONEXIÓN") {

                Text(
                    text = "MQTT: recepción de estados",
                    color = Celeste,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Transporte: MQTT con TLS",
                    color = Gris,
                    fontSize = 13.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        text = "●",
                        color = if (mqttConectado)
                            Color(0xFF4CAF50)
                        else
                            Color(0xFFFF5252),
                        fontSize = 22.sp
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = if (mqttConectado)
                            "CONECTADO"
                        else
                            "DESCONECTADO",
                        color = if (mqttConectado)
                            Color(0xFF4CAF50)
                        else
                            Color(0xFFFF5252),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Text(
                    text = if (mqttConectado)
                        "Recibiendo información del sistema"
                    else
                        "Esperando conexión con el servidor MQTT",
                    color = Gris,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ESTADO DEL CONDUCTOR
            TarjetaSistema(titulo = "ESTADO DEL CONDUCTOR") {

                Text(
                    text = estado,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorEstado
                )

                Text(
                    text = when (estado) {
                        "NORMAL" -> "Conductor despierto"
                        "PRECAUCIÓN" -> "Somnolencia detectada"
                        "ALERTA" -> "Riesgo de quedarse dormido"
                        "Desconectado" -> "Se perdió la conexión MQTT"
                        else -> "Esperando un estado válido del dispositivo"
                    },
                    color = Gris
                )


            }

            Spacer(modifier = Modifier.height(18.dp))

            // SISTEMA DE ALERTAS
            TarjetaSistema(titulo = "SISTEMA DE ALERTAS") {

                Alerta(
                    "Vibración",
                    if (vibracion) "ACTIVADA" else "En espera",
                    vibracion
                )

                Alerta(
                    "Alarma sonora",
                    if (alarma) "ACTIVADA" else "En espera",
                    alarma
                )

                Alerta(
                    "Alerta visual",
                    estado,
                    vibracion
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ALMACENAMIENTO TEMPORAL
            TarjetaSistema(titulo = "ALMACENAMIENTO TEMPORAL") {
                Text(text = sincronizacion, color = Gris, fontSize = 13.sp)

                Text(
                    text = "Registros MQTT guardados: $cantidadRegistros / 50",
                    color = Blanco,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Último estado recibido: $ultimoEstadoGuardado",
                    color = Celeste,
                    fontSize = 14.sp
                )

                Text(
                    text = "Los mensajes recibidos se guardan localmente en el celular.",
                    color = Gris,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(25.dp))

            Text(
                text = "HELPING YOU DRIVE SAFELY",
                color = Celeste,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedButton(
                onClick = alCerrarSesion,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Blanco
                )
            ) {
                Text("CERRAR SESIÓN")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun TarjetaSistema(
    titulo: String,
    contenido: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Tarjeta
        )
    ) {

        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            Text(
                text = titulo,
                color = Celeste,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            contenido()
        }
    }
}

@Composable
fun Alerta(
    nombre: String,
    estado: String,
    activa: Boolean
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            nombre,
            color = Blanco,
            fontSize = 14.sp
        )

        Text(
            estado,
            color = if (activa)
                Color(0xFFFFB300)
            else
                Color(0xFF81C784),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
