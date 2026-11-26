# Verificación de la versión final para tesis

Versión de la aplicación: 1.0.0.
Archivo instalable: Barberia-Puma-Final-Tesis.apk.
Propósito: instalación y demostración del proyecto de tesis. No se ha publicado en tiendas.

## Resultados automáticos

- Compilación de la aplicación: correcta.
- Pruebas de lógica, horarios, reservas, fidelidad, organización y contraste: 45 aprobadas, 0 fallos.
- Pruebas de interfaz en el emulador: 8 aprobadas, 0 fallos.
- Revisión estática de Android: 0 errores; 46 advertencias y 4 sugerencias no bloqueantes.
- Verificación de formato del cambio: sin errores.

Las pruebas de interfaz cubren presentación, login, selección de rol, acceso con Google mediante callback de prueba, presencia de redes sociales, navegación entre pestañas, ausencia de botones duplicados en el inicio del personal y autorización previa al uso de fotografías. La prueba del botón de Google no inicia sesión en una cuenta real.

## Límites de la verificación

Queda pendiente comprobar el recorrido completo contra Firebase con cuentas reales de cliente, barbero y dueño, además de cámara, notificaciones y apertura de redes en el teléfono de presentación. No se generaron reservas, cobros ni mensajes reales para simular esta validación.

TikTok conserva su acceso visual y requiere su enlace si todavía no se configuró. Los vínculos de Facebook e Instagram están integrados con los datos proporcionados por el usuario.

El APK se instala como compilación de prueba con la firma de desarrollo existente. Es adecuado para esta entrega interna de tesis; no se presenta como paquete publicado en una tienda.

La organización de cada función se detalla en ORGANIZACION_FINAL.md.

## Actualización de reservas — 25/11/2026

- Perfilado de barba forma parte del catálogo inicial; la reserva admite también el nombre Perfilación de barba sin repetirlo.
- Inicio del barbero y del dueño que atiende muestra sus solicitudes pendientes con cliente, servicios, fecha y aceptación directa.
- La aceptación comparte la transacción de Agenda y comprueba estado, asignación, horario y cruces.
- Las solicitudes pendientes se muestran en su sección; Próxima atención muestra citas ya confirmadas.
- Pruebas nuevas: selección de barba, filtrado por barbero y fecha, aceptación desde Inicio, bloqueo durante el proceso y acceso a Agenda.
- Las 8 pruebas de interfaz se ejecutaron directamente en el emulador; no se crearon reservas reales.

## Servicios y concurrencia del cliente — 25/11/2026

Se creó Perfilación de barba en Firebase (S/10, 15 minutos). Se desplegaron las reglas específicas de reservas y se verificó que tres solicitudes simultáneas al mismo horario y barbero guardan una sola cita. Detalles y límites de prueba en VERIFICACION_RESERVAS.md. La nueva prueba de interfaz del servicio también pasó; las pruebas anteriores de otros paneles no se repitieron en esta actualización.

## Aviso automático de reservas

Se integró Firebase Messaging y se preparó la función del servidor. El aviso remoto con la aplicación cerrada NO está activado: el proyecto tiene facturación deshabilitada y hace falta Blaze para desplegar Cloud Functions. Detalles y pruebas en VERIFICACION_NOTIFICACIONES.md.

## Recomendador de cortes — 26/11/2026

Se implementó medición frontal por contorno alineado a los ojos, comprobación de toma lateral, datos del cabello confirmados por el barbero y referencias locales exactas para diez cortes. Un estilo sin referencia ofrece un enlace de búsqueda y nunca la imagen de otro corte. Se añadió registro local y exportación opcional de evaluaciones sin fotografías ni nombres, con autorización adicional.

El motor sigue usando reglas iniciales pendientes de validación profesional: no se entrenó un modelo propio ni se declaró precisión. La toma lateral se valida y mide para revisión, pero no se usa para inventar una forma del cráneo. Alcance, prioridades y trabajo de validación pendiente en recomendador-cortes-v2.json.

Se aprobaron 33 pruebas unitarias y tres pruebas de detección con fotografías de ejemplo en el emulador, incluyendo una frontal, una lateral controlada, una imagen con dos rostros e imágenes insuficientes. Estas comprobaciones técnicas no miden el acierto estético de los cortes.

## Preferencias clásicas y costados suaves — 26/11/2026

El barbero confirma estilo, acabado de costados y peinado con el cliente. Clásico y discreto prioriza cortes tradicionales; conservar cabello excluye fades genéricos y rapados; desde n.º 1 indica no bajar a cero ni piel. Se puede elegir raya al medio, al lado o caída natural, sin inferir gustos por la edad. Las indicaciones solicitan conexión gradual para evitar un escalón o efecto casco. La longitud disponible sigue limitando las opciones y no se completan tres resultados con cortes incompatibles.

El motor contempla 15 estilos: 12 referencias locales y tres enlaces de búsqueda cuando falta la imagen exacta. La exportación guarda también estas preferencias. Continúa siendo un sistema de reglas iniciales, no un modelo propio entrenado.

Compilación correcta, 39 pruebas unitarias y 6 de interfaz aprobadas en esta actualización. Detalles del alcance en recomendador-cortes-v3.json.

## Cancelación y recordatorios del cliente — 26/11/2026

Se reforzó la cancelación atómica con lectura de los bloques actuales y protección contra cancelaciones repetidas que afectarían una reserva posterior. Se retiran los avisos locales al cancelar. El seguimiento de una cita confirmada ahora programa y conserva sus alarmas; actualiza la programación al cambiar de hora y reintenta la verificación si no hay conexión. Se añadieron sonido, vibración, deduplicación, conservación al reabrir la misma cuenta y protección frente a alarmas de horarios anteriores.

Compilación correcta, 45 pruebas unitarias aprobadas y 5 pruebas nuevas de recordatorios en Android aprobadas. Firestore Emulator verificó liberación de 15 y 105 minutos y una sola reserva ganadora entre tres intentos después de cancelar. No se crearon citas de prueba en producción. La entrega programada en un teléfono físico sigue pendiente de demostración. Límites de temporización y del seguimiento en segundo plano en cancelacion-recordatorios-cliente.json.
