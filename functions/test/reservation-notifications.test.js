import test from 'node:test';
import assert from 'node:assert/strict';
import { notifyNewReservation } from '../reservation-notifications.js';

const appointment = { estado: 'pendiente', barberoUid: 'barbero', clienteUid: 'cliente', clienteNombre: 'Cris',
  servicioNombre: 'Perfilación de barba', fecha: '30/11/2026', horaVisible: '10:00 AM', inicio: 2000 };
function fixture(overrides = {}) {
  const sent = [], removed = [];
  return { sent, removed, dependencies: {
    getAppointment: async () => appointment,
    getBarber: async uid => { assert.equal(uid, 'barbero'); return { rol: 'barbero', activo: true }; },
    getDevices: async uid => { assert.equal(uid, 'barbero'); return [{ id: 'phone', token: 'token-barbero' }]; },
    send: async message => { sent.push(message); return { successCount: 1, responses: [{ success: true }] }; },
    removeInvalidDevice: async (uid, device) => removed.push([uid, device]), ...overrides
  } };
}
test('sends an urgent data message only to the assigned barber with the reservation details', async () => {
  const f = fixture();
  assert.equal(await notifyNewReservation('cita', appointment, f.dependencies, 1000), 1);
  assert.deepEqual(f.sent[0].tokens, ['token-barbero']);
  assert.equal(f.sent[0].android.priority, 'high');
  assert.equal(f.sent[0].data.citaId, 'cita');
  assert.equal(f.sent[0].data.destinatarioUid, 'barbero');
  assert.match(f.sent[0].data.mensaje, /Cris.*Perfilación de barba.*10:00 AM/);
  assert.equal(f.sent[0].notification, undefined); // Android checks the signed-in account before displaying it.
});
for (const changed of [{ estado: 'cancelada' }, { barberoUid: 'otro' }, { inicio: 500 }]) {
  test(`does not send a stale event: ${JSON.stringify(changed)}`, async () => {
    const f = fixture({ getAppointment: async () => ({ ...appointment, ...changed }) });
    assert.equal(await notifyNewReservation('cita', appointment, f.dependencies, 1000), 0);
    assert.equal(f.sent.length, 0);
  });
}
test('ignores direct attended services and missing assignees', async () => {
  const f = fixture();
  assert.equal(await notifyNewReservation('cita', { ...appointment, estado: 'atendida' }, f.dependencies, 1000), 0);
  assert.equal(await notifyNewReservation('cita', { ...appointment, barberoUid: '' }, f.dependencies, 1000), 0);
  assert.equal(f.sent.length, 0);
});
test('does not send to an inactive barber or a client role', async () => {
  for (const barber of [{ rol: 'barbero', activo: false }, { rol: 'cliente', activo: true }]) {
    const f = fixture({ getBarber: async () => barber });
    assert.equal(await notifyNewReservation('cita', appointment, f.dependencies, 1000), 0);
  }
});
test('removes an expired registration token', async () => {
  const f = fixture({ send: async () => ({ successCount: 0, responses: [{ success: false, error: { code: 'messaging/registration-token-not-registered' } }] }) });
  assert.equal(await notifyNewReservation('cita', appointment, f.dependencies, 1000), 0);
  assert.equal(f.removed[0][0], 'barbero');
  assert.equal(f.removed[0][1].id, 'phone');
});
test('retries temporary failures instead of silently losing the notification', async () => {
  const f = fixture({ send: async () => ({ successCount: 0, responses: [{ success: false, error: { code: 'messaging/server-unavailable' } }] }) });
  await assert.rejects(notifyNewReservation('cita', appointment, f.dependencies, 1000), /FCM_TRANSIENT/);
});
test('does not send when the barber has no registered phone', async () => {
  const f = fixture({ getDevices: async () => [] });
  assert.equal(await notifyNewReservation('cita', appointment, f.dependencies, 1000), 0);
  assert.equal(f.sent.length, 0);
});
