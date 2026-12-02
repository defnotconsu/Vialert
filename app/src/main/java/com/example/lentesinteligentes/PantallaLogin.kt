
package com.example.lentesinteligentes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.firebase.auth.GoogleAuthProvider

private val FondoLogin = Color(0xFF101B2D)
private val CelesteLogin = Color(0xFF36D6E7)

@Composable
fun PantallaLogin(
    googleSignInClient: GoogleSignInClient,
    alIniciarSesion: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(false) }

    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { resultado ->

        if (resultado.resultCode == Activity.RESULT_OK) {
            try {
                val cuenta = GoogleSignIn.getSignedInAccountFromIntent(
                    resultado.data
                ).getResult(com.google.android.gms.common.api.ApiException::class.java)

                val credencial = GoogleAuthProvider.getCredential(
                    cuenta.idToken,
                    null
                )

                auth.signInWithCredential(credencial)
                    .addOnCompleteListener { tarea ->
                        if (tarea.isSuccessful) {
                            alIniciarSesion()
                        } else {
                            mensaje = tarea.exception?.localizedMessage
                                ?: "Error al iniciar sesión con Google"
                        }
                    }

            } catch (e: Exception) {
                mensaje = e.localizedMessage ?: "No se pudo iniciar sesión con Google"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "👓 ${stringResource(R.string.app_name)}",
            color = CelesteLogin,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "Inicia sesión en tu cuenta",
            color = Color.White
        )

        Spacer(modifier = Modifier.height(28.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo electrónico") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.isBlank()) {
                    mensaje = "Completa todos los campos"
                } else {
                    cargando = true
                    mensaje = ""

                    auth.signInWithEmailAndPassword(
                        email.trim(),
                        password
                    ).addOnCompleteListener { tarea ->
                        cargando = false

                        if (tarea.isSuccessful) {
                            alIniciarSesion()
                        } else {
                            mensaje = tarea.exception?.localizedMessage
                                ?: "No se pudo iniciar sesión"
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !cargando
        ) {
            Text("INICIAR SESIÓN")
        }

        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    mensaje = "Ingresa un correo y una contraseña de al menos 6 caracteres"
                } else {
                    cargando = true
                    mensaje = ""

                    auth.createUserWithEmailAndPassword(
                        email.trim(),
                        password
                    ).addOnCompleteListener { tarea ->
                        cargando = false

                        if (tarea.isSuccessful) {
                            alIniciarSesion()
                        } else {
                            mensaje = tarea.exception?.localizedMessage
                                ?: "No se pudo crear la cuenta"
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !cargando,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF263B55)
            )
        ) {
            Text("CREAR CUENTA")
        }
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                googleLauncher.launch(googleSignInClient.signInIntent)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !cargando
        ) {
            Text("🌐 INICIAR SESIÓN CON GOOGLE")
        }
        if (cargando) {
            CircularProgressIndicator(color = CelesteLogin)
        }

        if (mensaje.isNotBlank()) {
            Text(
                mensaje,
                color = Color(0xFFFFB3B3),
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}
