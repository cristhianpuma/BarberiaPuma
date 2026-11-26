# Servicios del cliente y reservas simultáneas — 25/11/2026

El servicio `servicios/perfilado_barba` se creó y verificó en Firebase con nombre Perfilación de barba, precio S/10, duración 15 minutos y estado activo.

La aplicación reserva bloques reales de 15 minutos. Una barba sola ocupa un bloque; los servicios combinados suman su duración. Se mantiene el máximo de 105 minutos.

La reserva guarda la cita y todos los bloqueos en una transacción. Varios teléfonos que intenten reservar el mismo horario con el mismo barbero compiten por los mismos documentos: solo una transacción puede completar la reserva. Los demás reciben horario ocupado. Las reglas del servidor también impiden sobrescribir un bloqueo activo, incluso si un cliente omite la transacción.

## Comprobaciones

- Compilación correcta y 23 pruebas unitarias aprobadas.
- Prueba de interfaz del cliente aprobada: selección de Perfilación de barba, S/10, 15 minutos.
- Prueba de integración con las reglas exactas del servidor en Firestore Emulator: tres clientes simultáneos, una reserva guardada, dos respuestas de horario ocupado.
- Intento directo de sobrescribir un horario ocupado: rechazado por las reglas.
- El siguiente bloque queda disponible tras una barba de 15 minutos.
- Otro barbero puede atender a la misma hora.
- Una reserva combinada de barba y ondulación, de 105 minutos, guarda siete bloqueos.
- El barbero asignado puede confirmar las citas de 15 y 105 minutos.

La concurrencia se probó en el emulador del servidor, sin generar citas ficticias en la base de datos real. Aún corresponde hacer la demostración física con los teléfonos de los jurados.

## Reglas desplegadas

`firestore.reservas.rules` conserva las reglas que estaban en el servidor para los demás módulos y actualiza únicamente las validaciones necesarias para servicios, citas y disponibilidad. `firebase.reservas.json` permite desplegar ese archivo de forma independiente. El identificador de la versión activa está en ACTUALIZACION_RESERVAS_SERVIDOR.json; la versión anterior se conserva en Firebase para recuperación.

## Repetir la prueba local

Iniciar Firestore Emulator en 127.0.0.1:8187, proyecto demo-puma-reservations, con firestore.reservas.rules y Java configurado con idioma inglés. Ejecutar `node tests/reservation-race.mjs`. La prueba borra únicamente la base de datos de ese emulador local; nunca usa la base de datos real.

Instalar Barberia-Puma-Final-Tesis.apk en todos los teléfonos de la demostración para que compartan el comportamiento actualizado de las reservas de 15 minutos.
