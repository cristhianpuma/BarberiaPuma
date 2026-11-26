# Aviso automático al barbero

Función Firestore de segunda generación, Node.js 22, sin claves privadas en el repositorio. Se configura con firebase.notificaciones.json. Requiere plan Blaze para desplegar; todavía no está desplegada.

Instalar dependencias con `pnpm install --frozen-lockfile` en este directorio y ejecutar `node --test test/*.test.js`. La función se exporta como avisarNuevaReserva y su disparador es la creación de citas/{citaId}.

El servidor envía datos por FCM con prioridad alta. El APK verifica el destinatario actual y evita duplicados antes de crear la notificación sonora. No se usa un payload de notificación que Android pudiera mostrar automáticamente después de cambiar de cuenta.

Los fallos temporales provocan reintento del evento; las entregas pueden repetirse y el APK deduplica por cita. Los tokens inválidos se retiran mediante transacción solo si el registro no ha rotado a otro token.

Para desplegar, desde la raíz del proyecto: `firebase deploy --config firebase.notificaciones.json --only functions:puma-notificaciones --project barberia-puma`.

Los mínimos de instancias son cero y el máximo es dos. Esto limita el escalado, no constituye un tope de gasto. Consultar la facturación del proyecto antes de habilitar el plan.
