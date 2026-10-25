package com.example.barberia_puma

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val OWNER_EMAIL = "cristhianpuma95@gmail.com"

private suspend fun <T> Task<T>.resultAwait(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener {
            if (continuation.isActive) {
                continuation.resume(it)
            }
        }

        addOnFailureListener {
            if (continuation.isActive) {
                continuation.resumeWithException(it)
            }
        }

        addOnCanceledListener {
            continuation.cancel()
        }
    }

@Composable
fun GoogleAccessApp() {
    val context = LocalContext.current
    val webClientId = stringResource(R.string.default_web_client_id)
    val auth = remember { FirebaseAuth.getInstance() }
    val database = remember { FirebaseFirestore.getInstance() }
    val credentials = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val navigationPreferences = remember {
        context.getSharedPreferences("ultimo_panel_por_cuenta", android.content.Context.MODE_PRIVATE)
    }

    var user by remember {
        mutableStateOf(auth.currentUser)
    }

    var entry by rememberSaveable {
        val savedUid = auth.currentUser?.uid
        mutableStateOf(
            savedUid?.let { navigationPreferences.getString("panel_$it", null) }
                ?.takeIf { it in setOf("Cliente", "Barbero") }
                ?: if (auth.currentUser == null) "bienvenida" else "Barbero"
        )
    }

    LaunchedEffect(user?.uid, entry) {
        val currentUid = user?.uid ?: return@LaunchedEffect
        if (entry in setOf("Cliente", "Barbero")) {
            navigationPreferences.edit().putString("panel_$currentUid", entry).apply()
        }
    }

    var busy by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf("")
    }

    var role by remember {
        mutableStateOf<String?>(null)
    }

    var accountActive by remember {
        mutableStateOf(true)
    }

    var profileName by remember {
        mutableStateOf(auth.currentUser?.displayName.orEmpty())
    }

    var retry by remember {
        mutableIntStateOf(0)
    }

    BackHandler(
        enabled = !busy && (
            (user == null && entry != "bienvenida") ||
                (user != null && role == "Barbero" && entry == "Cliente")
            )
    ) {
        if (user == null) {
            entry = "bienvenida"
            message = ""
        } else {
            entry = "Barbero"
            message = ""
        }
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            user = it.currentUser
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(user?.uid, retry) {
        role = null
        accountActive = true
        profileName = user?.displayName.orEmpty()

        val current = user ?: return@LaunchedEffect
        message = ""

        try {
            val isOwner = current.email.equals(
                OWNER_EMAIL,
                ignoreCase = true
            )

            val userDocument = database
                .collection("usuarios")
                .document(current.uid)

            val firstSnapshot = userDocument
                .get()
                .resultAwait()

            val newProfile = mapOf(
                "uid" to current.uid,
                "nombre" to (current.displayName ?: ""),
                "correo" to (current.email ?: ""),
                "fotoUrl" to (current.photoUrl?.toString() ?: ""),
                "ultimoAcceso" to FieldValue.serverTimestamp()
            )

            if (!firstSnapshot.exists()) {
                userDocument.set(
                    newProfile + mapOf(
                        "rol" to if (isOwner) "dueno" else "cliente",
                        "activo" to true,
                        "creadoEn" to FieldValue.serverTimestamp()
                    )
                ).resultAwait()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fotoUrl" to (current.photoUrl?.toString() ?: ""),
                    "ultimoAcceso" to FieldValue.serverTimestamp()
                ).apply {
                    // Conserva el nombre que el usuario editó dentro de MI PERFIL.
                    if (firstSnapshot.getString("nombre").isNullOrBlank()) {
                        current.displayName?.takeIf { it.isNotBlank() }?.let {
                            put("nombre", it)
                        }
                    }
                    if (isOwner) {
                        put("rol", "dueno")
                        put("activo", true)
                    }
                }

                userDocument.set(
                    updates,
                    SetOptions.merge()
                ).resultAwait()
            }

            val savedDocument = userDocument
                .get()
                .resultAwait()

            val savedRole = if (isOwner) {
                "dueno"
            } else {
                savedDocument.getString("rol")
            }

            accountActive = if (isOwner) {
                true
            } else {
                savedDocument.getBoolean("activo") ?: true
            }

            role = when (savedRole) {
                "cliente" -> "Cliente"
                "barbero" -> "Barbero"
                "dueno" -> "Dueño"
                else -> error("Rol desconocido")
            }
            if (role == "Cliente") entry = "Cliente"
        } catch (error: CancellationException) {
            throw error
        } catch (error: FirebaseAuthInvalidUserException) {
            auth.signOut()
            message = "La sesión ya no está disponible. Vuelve a ingresar."
        } catch (error: Exception) {
            message =
                "No pudimos guardar o verificar tu perfil. Revisa tu conexión."
        }
    }

    DisposableEffect(user?.uid) {
        val current = user
        val registration = current?.let { firebaseUser ->
            database.collection("usuarios").document(firebaseUser.uid)
                .addSnapshotListener { document, error ->
                    if (error != null) {
                        message = "No se pudo actualizar el estado de tu cuenta. Revisa tu conexión."
                        return@addSnapshotListener
                    }
                    if (document == null || !document.exists()) return@addSnapshotListener

                    profileName = document.getString("nombre")
                        ?.takeIf { it.isNotBlank() }
                        ?: firebaseUser.displayName.orEmpty()
                    val isOwner = firebaseUser.email.equals(OWNER_EMAIL, ignoreCase = true)
                    val liveRole = if (isOwner) "dueno" else document.getString("rol")
                    accountActive = isOwner || (document.getBoolean("activo") ?: true)
                    role = when (liveRole) {
                        "cliente" -> "Cliente"
                        "barbero" -> "Barbero"
                        "dueno" -> "Dueño"
                        else -> null
                    }
                }
        }
        onDispose { registration?.remove() }
    }

    fun logout() {
        scope.launch {
            busy = true
            auth.signOut()
            role = null
            accountActive = true
            entry = "bienvenida"
            message = ""

            try {
                credentials.clearCredentialState(
                    ClearCredentialStateRequest()
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message =
                    "Sesión cerrada. Google podría recordar tu última cuenta."
            } finally {
                busy = false
            }
        }
    }

    if (
        user == null &&
        entry == "bienvenida" &&
        !busy
    ) {
        PantallaBienvenida(
            irCliente = {
                entry = "Cliente"
                message = ""
            },
            irBarbero = {
                entry = "Barbero"
                message = ""
            }
        )

        return
    }

    if (
        user != null &&
        role == "Dueño"
    ) {
        OwnerDashboard(
            nombre = profileName.ifBlank { "Dueño" },
            correo = user?.email.orEmpty(),
            uid = user?.uid.orEmpty(),
            cerrarSesion = {
                logout()
            }
        )

        return
    }

    if (
        user != null &&
        role == "Cliente" &&
        entry != "Barbero"
    ) {
        ClientDashboard(
            nombre = profileName.ifBlank { "Cliente" },
            correo = user?.email.orEmpty(),
            uid = user?.uid.orEmpty(),
            cerrarSesion = { logout() }
        )
        return
    }

    if (
        user != null &&
        role == "Barbero" &&
        entry == "Cliente"
    ) {
        ClientDashboard(
            nombre = profileName.ifBlank { "Cliente" },
            correo = user?.email.orEmpty(),
            uid = user?.uid.orEmpty(),
            cerrarSesion = { logout() }
        )
        return
    }

    if (
        user != null &&
        role == "Barbero" &&
        !accountActive
    ) {
        PantallaCuentaDesactivada(
            correo = user?.email.orEmpty(),
            entrarComoCliente = {
                entry = "Cliente"
                message = ""
            },
            cerrarSesion = {
                logout()
            }
        )

        return
    }

    if (
        user != null &&
        role == "Barbero" &&
        accountActive
    ) {
        BarberDashboard(
            nombre = profileName.ifBlank { "Barbero" },
            correo = user?.email.orEmpty(),
            uid = user?.uid.orEmpty(),
            cerrarSesion = {
                logout()
            }
        )

        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
            .safeDrawingPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🐆 BARBERÍA PUMA",
            color = Color(0xFFD4AF37),
            fontSize = 26.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        if (user != null) {
            if (role == null) {
                Text(
                    text = "Verificando tu acceso…",
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(18.dp))

                if (message.isBlank()) {
                    CircularProgressIndicator(
                        color = Color(0xFFD4AF37)
                    )
                } else {
                    Button(
                        onClick = {
                            retry++
                        }
                    ) {
                        Text("Reintentar")
                    }
                }
            } else if (
                entry == "Barbero" &&
                role == "Cliente"
            ) {
                Text(
                    text = "Esta cuenta no tiene acceso de barbero. " +
                            "Solicita al dueño que la autorice.",
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        entry = "Cliente"
                    }
                ) {
                    Text("Entrar como cliente")
                }
            } else {
                Text(
                    text = "Hola, ${user?.displayName ?: "bienvenido"}",
                    color = Color.White,
                    fontSize = 24.sp
                )

                Text(
                    text = user?.email.orEmpty(),
                    color = Color.LightGray
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Módulo de $role",
                    color = Color(0xFFD4AF37),
                    fontSize = 22.sp
                )

                Text(
                    text = "Tu sesión está lista. " +
                            "El siguiente paso será reservar tu cita.",
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
            }

            TextButton(
                onClick = {
                    logout()
                },
                enabled = !busy
            ) {
                Text("Cerrar sesión")
            }
        } else {
            Text(
                text = "Acceso de $entry",
                color = Color.White,
                fontSize = 26.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Elige tu cuenta de Google para continuar",
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                onClick = {
                    scope.launch {
                        busy = true
                        message = ""

                        try {
                            val googleOption =
                                GetSignInWithGoogleOption
                                    .Builder(webClientId)
                                    .build()

                            val request =
                                GetCredentialRequest
                                    .Builder()
                                    .addCredentialOption(googleOption)
                                    .build()

                            val credential = credentials
                                .getCredential(
                                    context as Activity,
                                    request
                                )
                                .credential

                            require(
                                credential is CustomCredential &&
                                        credential.type ==
                                        GoogleIdTokenCredential
                                            .TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            )

                            val googleCredential =
                                GoogleIdTokenCredential
                                    .createFrom(credential.data)

                            val firebaseCredential =
                                GoogleAuthProvider.getCredential(
                                    googleCredential.idToken,
                                    null
                                )

                            auth.signInWithCredential(
                                firebaseCredential
                            ).resultAwait()
                        } catch (
                            error: GetCredentialCancellationException
                        ) {
                            message =
                                "Puedes elegir tu cuenta cuando quieras."
                        } catch (
                            error: NoCredentialException
                        ) {
                            message =
                                "Agrega una cuenta de Google al dispositivo."
                        } catch (
                            error: CancellationException
                        ) {
                            throw error
                        } catch (
                            error: Exception
                        ) {
                            message =
                                "No pudimos iniciar sesión con Google."
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text(
                    text = if (busy) {
                        "Conectando…"
                    } else {
                        "Continuar con Google"
                    }
                )
            }

            TextButton(
                enabled = !busy,
                onClick = {
                    entry = "bienvenida"
                    message = ""
                }
            ) {
                Text("← Volver")
            }
        }

        if (message.isNotBlank()) {
            Text(
                text = message,
                color = Color(0xFFD4AF37),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PantallaCuentaDesactivada(
    correo: String,
    entrarComoCliente: () -> Unit,
    cerrarSesion: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
            .safeDrawingPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🔒",
            fontSize = 65.sp
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Cuenta desactivada",
            color = Color.White,
            fontSize = 28.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = correo,
            color = Color(0xFFD4AF37)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "El dueño desactivó temporalmente tu acceso como barbero.",
            color = Color.LightGray,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = entrarComoCliente,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD4AF37),
                contentColor = Color.Black
            )
        ) {
            Text("Entrar como cliente")
        }

        TextButton(
            onClick = cerrarSesion
        ) {
            Text(
                text = "Cerrar sesión",
                color = Color(0xFFD4AF37)
            )
        }
    }
}
