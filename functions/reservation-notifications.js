const invalidTokens = new Set(['messaging/registration-token-not-registered', 'messaging/invalid-registration-token']);
const millis = value => typeof value?.toMillis === 'function' ? value.toMillis() : Number(value);

export async function notifyNewReservation(id, original, dependencies, now = Date.now()) {
  if (!original || original.estado !== 'pendiente' || !original.barberoUid || !original.clienteUid) return 0;
  // A queued/retried event can arrive after cancellation, reassignment or the appointment time.
  const current = await dependencies.getAppointment(id);
  if (!current || current.estado !== 'pendiente' || current.barberoUid !== original.barberoUid ||
      !Number.isFinite(millis(current.inicio)) || millis(current.inicio) <= now) return 0;
  const uid = current.barberoUid;
  const barber = await dependencies.getBarber(uid);
  if (!barber || barber.activo === false || !['barbero', 'dueno'].includes(barber.rol)) return 0;
  const devices = (await dependencies.getDevices(uid)).filter(device => typeof device.token === 'string' && device.token.length > 0);
  const service = current.servicioNombre || current.corteNombre || 'un servicio';
  const data = {
    tipo: 'nueva_reserva', destinatarioUid: uid, citaId: id,
    titulo: 'Nueva reserva · Barbería Puma',
    mensaje: `${current.clienteNombre || 'Un cliente'} solicitó ${service} para ${current.fecha || ''} a las ${current.horaVisible || current.hora || ''}. Abre la aplicación para aceptarla.`
  };
  let delivered = 0;
  let retryNeeded = false;
  for (let offset = 0; offset < devices.length; offset += 500) {
    const batch = devices.slice(offset, offset + 500);
    const result = await dependencies.send({ tokens: batch.map(device => device.token), data,
      android: { priority: 'high', ttl: 60 * 60 * 1000 } });
    delivered += result.successCount;
    for (let index = 0; index < result.responses.length; index++) {
      const response = result.responses[index];
      if (response.success) continue;
      if (invalidTokens.has(response.error?.code)) await dependencies.removeInvalidDevice(uid, batch[index]);
      else retryNeeded = true;
    }
  }
  // FCM and Firestore events can be delivered more than once. Android deduplicates by appointment ID.
  if (retryNeeded) throw new Error('FCM_TRANSIENT_DELIVERY_FAILURE');
  return delivered;
}
