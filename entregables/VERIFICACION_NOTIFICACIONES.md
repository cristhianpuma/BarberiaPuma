# Notificaciones automáticas de nuevas reservas

Estado: código Android y función de servidor preparados y probados. El envío real en segundo plano todavía NO está activado porque el proyecto barberia-puma tiene billingEnabled=false. No se vinculó ninguna cuenta de facturación ni se cambió el plan.

## Implementado

- Firebase Messaging registra cada teléfono en usuarios/{uid}/dispositivos/{id}, actualiza el token cuando cambia y retira el registro al cerrar sesión cuando hay conexión.
- La función avisarNuevaReserva se dispara al crear citas/{citaId}. Verifica que siga pendiente, sea futura y esté asignada a un barbero o dueño activo.
- Envía un mensaje de datos de prioridad alta a los teléfonos de ese barbero. El mensaje incluye cliente, servicio, fecha y hora.
- Android verifica la cuenta actualmente abierta antes de mostrar el aviso. Los mensajes de cuentas anteriores se descartan.
- El aviso tiene canal de importancia alta, sonido del sistema y vibración. Al tocarlo se abre la aplicación, donde están las solicitudes pendientes y la aceptación rápida.
- El aviso local de la pantalla y el mensaje remoto se deduplican por reserva para que no suene dos veces.
- Se conservó el aviso local con la app abierta, incluso para el dueño que también atiende.
- Las reglas de registro de teléfonos se desplegaron y verificaron en Firebase. Solo cada usuario puede leer/escribir sus propios registros; el servidor usa credenciales administradas por Google, sin claves dentro del APK.

## Comprobado

- APK compilado y 25 pruebas unitarias de Android aprobadas.
- Nueve pruebas del envío de servidor aprobadas, con simulación del transporte FCM: destinatario, datos, prioridad, cancelación, reasignación, fecha pasada, perfil inactivo, registro inválido, fallo temporal y ausencia de teléfonos.
- El punto de entrada de Cloud Functions carga correctamente con las dependencias instaladas.
- Una prueba de notificación en Android aprobada: aviso único, contenido, intención de apertura, canal con sonido, vibración e importancia alta. No es una prueba de entrega real FCM.
- Firestore Emulator: registro del teléfono permitido a su dueño; lectura, listado y modificación por terceros rechazados. Volvieron a pasar las comprobaciones de reservas simultáneas y de duración de 15 minutos.

## Pendiente para activar el envío real

1. El titular debe decidir si habilita Blaze y vincula una cuenta de facturación. Cloud Functions exige ese plan para desplegar; Firebase Cloud Messaging es un servicio distinto.
2. Desplegar únicamente la función preparada: `firebase deploy --config firebase.notificaciones.json --only functions:puma-notificaciones --project barberia-puma`. Las reglas de teléfonos ya están desplegadas.
3. Instalar el APK actualizado en el teléfono del barbero, iniciar sesión y conceder notificaciones.
4. Hacer una reserva real desde otro teléfono y comprobar la entrega con la app del barbero en primer plano y luego en segundo plano/con la pantalla bloqueada.

No se creó una reserva ficticia en producción ni se envió una notificación real a otro usuario para afirmar que está activado.

Los avisos necesitan conexión y permiso de notificaciones. El sonido respeta la configuración del teléfono, incluido silencio y No molestar. FCM intenta entregar con prioridad alta, pero no garantiza un plazo exacto; Android puede impedir mensajes si el usuario fuerza la detención de la aplicación.

Fuentes oficiales: https://firebase.google.com/docs/functions/get-started y https://firebase.google.com/docs/cloud-messaging/android/receive-messages.
