// Local Firestore emulator only. Never creates reservations in the live project.
import assert from 'node:assert/strict';

const project = 'demo-puma-reservations';
const database = `projects/${project}/databases/(default)`;
const origin = 'http://127.0.0.1:8187';
const base = `${origin}/v1/${database}/documents`;
const doc = path => `${database}/documents/${path}`;
const field = value => {
  if (value instanceof Date) return { timestampValue: value.toISOString() };
  if (Array.isArray(value)) return { arrayValue: { values: value.map(field) } };
  if (typeof value === 'boolean') return { booleanValue: value };
  if (typeof value === 'number') return { integerValue: String(value) };
  return { stringValue: value };
};
const write = (path, values) => ({ update: { name: doc(path), fields: Object.fromEntries(Object.entries(values).map(([k, v]) => [k, field(v)])) } });
const jwt = uid => {
  const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({ aud: project, iss: `https://securetoken.google.com/${project}`, sub: uid, user_id: uid, email: `${uid}@example.test`, iat: now, exp: now + 3600, firebase: { sign_in_provider: 'custom', identities: {} } })}.`;
};
async function call(suffix, body, auth = 'owner', method = 'POST') {
  const response = await fetch(`${base}${suffix}`, { method, headers: { Authorization: `Bearer ${auth}`, 'Content-Type': 'application/json' }, ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
  const result = await response.json();
  if (!response.ok) throw Object.assign(new Error(JSON.stringify(result)), { status: result.error?.status });
  return result;
}
await fetch(`${origin}/emulator/v1/${database}/documents`, { method: 'DELETE' });
await call(':commit', { writes: [
  write('usuarios/barbero', { nombre: 'Barbero prueba', correo: 'barbero@example.test', rol: 'barbero', activo: true }),
  write('usuarios/otro', { nombre: 'Barbero prueba', correo: 'barbero@example.test', rol: 'barbero', activo: true }),
  write('servicios/perfilado_barba', { nombre: 'Perfilación de barba', precio: 10, duracionMinutos: 15, activo: true }),
  write('servicios/ondulacion', { nombre: 'Ondulación', precio: 50, duracionMinutos: 90, activo: true }),
  write('configuracion/horarios', { apertura: '08:00', cierre: '22:00', diasAbiertos: [1, 2, 3, 4, 5, 6, 7] })
] });
const start = new Date(Date.now() + 7 * 86400_000);
start.setUTCHours(15, 0, 0, 0); // 10 AM in Lima.
const dateText = `${String(start.getUTCDate()).padStart(2, '0')}/${String(start.getUTCMonth() + 1).padStart(2, '0')}/${start.getUTCFullYear()}`;
const slotKey = (barber, time) => `${barber}_${time.toISOString().slice(0, 10).replaceAll('-', '')}_${String(time.getUTCHours() - 5).padStart(2, '0')}${String(time.getUTCMinutes()).padStart(2, '0')}`;
function bookingWrites(uid, barber, time, id) {
  const slot = slotKey(barber, time);
  const hour = `${String(time.getUTCHours() - 5).padStart(2, '0')}:${String(time.getUTCMinutes()).padStart(2, '0')}`;
  return [write(`citas/${id}`, {
    clienteUid: uid, clienteNombre: 'Jurado prueba', clienteCorreo: `${uid}@example.test`,
    servicioId: 'perfilado_barba', servicioIds: ['perfilado_barba'], serviciosSeleccionados: ['Perfilación de barba'],
    servicioNombre: 'Perfilación de barba', corteNombre: 'Perfilación de barba', servicioPrecio: 10, precioTotalSolicitado: 10,
    precioEstado: 'definido', duracionMinutos: 15, fecha: dateText, hora: hour, horaVisible: `${Number(hour.slice(0, 2)) % 12 || 12}:${hour.slice(3)} ${Number(hour.slice(0, 2)) >= 12 ? 'PM' : 'AM'}`,
    inicio: time, fin: new Date(time.getTime() + 15 * 60_000), slotIds: [slot], estado: 'pendiente',
    barberoUid: barber, barberoNombre: 'Barbero prueba', barberoCorreo: 'barbero@example.test', creadoEn: new Date()
  }), write(`disponibilidad/${slot}`, { barberoUid: barber, citaId: id, reservadoPor: uid, inicioSlot: time, activo: true, actualizadoEn: new Date() })];
}
let arrived = 0;
let release;
let barrier = new Promise(resolve => { release = resolve; });
async function reserve(uid, barber, time, id, race = false) {
  const auth = jwt(uid);
  for (let attempt = 0; attempt < 6; attempt++) {
    const { transaction } = await call(':beginTransaction', {}, auth);
    const documents = [doc(`disponibilidad/${slotKey(barber, time)}`), doc('servicios/perfilado_barba'), doc('configuracion/horarios')];
    const reads = await call(':batchGet', { documents, transaction }, auth);
    const occupied = reads.some(read => read.found?.name === documents[0] && read.found.fields.activo.booleanValue);
    if (occupied) {
      await call(':rollback', { transaction }, auth);
      return 'occupied';
    }
    if (race && attempt === 0) { if (++arrived === 3) release(); await barrier; }
    try {
      await call(':commit', { transaction, writes: bookingWrites(uid, barber, time, id) }, auth);
      return 'reserved';
    } catch (error) {
      if (error.status !== 'ABORTED') throw error;
    }
  }
  throw new Error('Transaction retry limit');
}
const results = await Promise.all(['jurado1', 'jurado2', 'jurado3'].map(uid => reserve(uid, 'barbero', start, uid, true)));
assert.equal(results.filter(value => value === 'reserved').length, 1);
assert.equal(results.filter(value => value === 'occupied').length, 2);
const saved = await call('/citas', undefined, 'owner', 'GET');
assert.equal(saved.documents.length, 1);
console.log('PASS: Three simultaneous clients: exactly one reservation, two occupied responses, one saved appointment.');
// Even bypassing the transaction must not overwrite another client's active slot.
await assert.rejects(call(':commit', { writes: bookingWrites('intruso', 'barbero', start, 'intruso') }, jwt('intruso')), error => error.status === 'PERMISSION_DENIED');
console.log('PASS: Rules reject overwriting an occupied slot.');
assert.equal(await reserve('jurado4', 'barbero', new Date(start.getTime() + 15 * 60_000), 'next'), 'reserved');
assert.equal(await reserve('jurado5', 'otro', start, 'other'), 'reserved');
console.log('PASS: A 15-minute beard reservation leaves the next slot free; a different barber remains available.');
// Full seven-slot reservation, including a beard add-on, exercises rule read limits.
const longStart = new Date(start.getTime() + 2 * 3600_000);
const longWrites = bookingWrites('jurado6', 'barbero', longStart, 'long');
const appointment = longWrites[0].update.fields;
appointment.servicioIds = field(['perfilado_barba', 'ondulacion']);
appointment.serviciosSeleccionados = field(['Perfilación de barba', 'Ondulación']);
appointment.servicioNombre = appointment.corteNombre = field('Perfilación de barba + Ondulación');
appointment.servicioPrecio = appointment.precioTotalSolicitado = field(60);
appointment.duracionMinutos = field(105);
appointment.fin = field(new Date(longStart.getTime() + 105 * 60_000));
appointment.slotIds = field(Array.from({ length: 7 }, (_, index) => slotKey('barbero', new Date(longStart.getTime() + index * 15 * 60_000))));
appointment.horaVisible = field('12:00 PM');
for (let index = 1; index < 7; index++) {
  const time = new Date(longStart.getTime() + index * 15 * 60_000);
  longWrites.push(write(`disponibilidad/${slotKey('barbero', time)}`, { barberoUid: 'barbero', citaId: 'long', reservadoPor: 'jurado6', inicioSlot: time, activo: true, actualizadoEn: new Date() }));
}
await call(':commit', { writes: longWrites }, jwt('jurado6'));
console.log('PASS: Beard plus ondulation saves all seven slots (105 minutes) within security rule limits.');
for (const id of ['next', 'long']) {
  const appointment = await call(`/citas/${id}`, undefined, 'owner', 'GET');
  appointment.fields.estado = field('confirmada');
  appointment.fields.actualizadoEn = field(new Date());
  await call(':commit', { writes: [{ update: appointment }] }, jwt('barbero'));
}
console.log('PASS: The assigned barber can confirm both 15-minute and 105-minute reservations.');
const phonePath = 'usuarios/barbero/dispositivos/phone-test';
const phoneWrite = write(phonePath, { token: 'fake-token-for-local-test', plataforma: 'android' });
phoneWrite.updateTransforms = [{ fieldPath: 'actualizadoEn', setToServerValue: 'REQUEST_TIME' }];
await call(':commit', { writes: [phoneWrite] }, jwt('barbero'));
await call(`/${phonePath}`, undefined, jwt('barbero'), 'GET');
await assert.rejects(call(`/${phonePath}`, undefined, jwt('jurado1'), 'GET'), error => error.status === 'PERMISSION_DENIED');
await assert.rejects(call(':commit', { writes: [phoneWrite] }, jwt('jurado1')), error => error.status === 'PERMISSION_DENIED');
await assert.rejects(call('/usuarios/barbero/dispositivos', undefined, jwt('jurado1'), 'GET'), error => error.status === 'PERMISSION_DENIED');
console.log('PASS: Only the signed-in owner of the phone registration can write/read its token; other accounts cannot read, list or overwrite it.');

async function cancelAsClient(id, uid) {
  const auth = jwt(uid);
  const { transaction } = await call(':beginTransaction', {}, auth);
  const current = (await call(':batchGet', { documents: [doc(`citas/${id}`)], transaction }, auth))[0].found;
  assert.equal(current.fields.clienteUid.stringValue, uid);
  if (current.fields.estado.stringValue === 'cancelada') {
    await call(':rollback', { transaction }, auth);
    return;
  }
  assert.ok(['pendiente', 'confirmada'].includes(current.fields.estado.stringValue));
  const slots = current.fields.slotIds.arrayValue.values.map(value => value.stringValue);
  const slotDocuments = await call(':batchGet', { documents: slots.map(slot => doc(`disponibilidad/${slot}`)), transaction }, auth);
  const releaseWrites = slotDocuments.map(({ found }) => {
    assert.equal(found.fields.citaId.stringValue, id);
    return { update: { name: found.name, fields: { ...found.fields, activo: field(false), actualizadoEn: field(new Date()) } } };
  });
  await call(':commit', { transaction, writes: [
    { update: { name: current.name, fields: { ...current.fields, estado: field('cancelada'), actualizadoEn: field(new Date()) } } },
    ...releaseWrites
  ] }, auth);
}
await cancelAsClient('next', 'jurado4');
assert.equal(await reserve('replacement', 'barbero', new Date(start.getTime() + 15 * 60_000), 'replacement'), 'reserved');
assert.equal(await reserve('neighbor', 'barbero', start, 'neighbor'), 'occupied');
console.log('PASS: Canceling a 15-minute appointment immediately frees its interval without freeing a neighbor.');
await cancelAsClient('long', 'jurado6');
for (let index = 0; index < 7; index++) {
  const slot = slotKey('barbero', new Date(longStart.getTime() + index * 15 * 60_000));
  const released = await call(`/disponibilidad/${slot}`, undefined, 'owner', 'GET');
  assert.equal(released.fields.activo.booleanValue, false);
}
arrived = 0;
barrier = new Promise(resolve => { release = resolve; });
const afterCancellation = await Promise.all(['retry1', 'retry2', 'retry3'].map(uid => reserve(uid, 'barbero', longStart, uid, true)));
assert.equal(afterCancellation.filter(value => value === 'reserved').length, 1);
assert.equal(afterCancellation.filter(value => value === 'occupied').length, 2);
await cancelAsClient('long', 'jurado6'); // An old repeated cancellation must not unlock the new reservation.
assert.equal(await reserve('stale-cancel-check', 'barbero', longStart, 'stale-cancel-check'), 'occupied');
for (let index = 1; index < 7; index++) {
  const time = new Date(longStart.getTime() + index * 15 * 60_000);
  assert.equal(await reserve(`free-${index}`, 'barbero', time, `free-${index}`), 'reserved');
}
console.log('PASS: Canceling 105 minutes frees all seven intervals; only one simultaneous replacement wins, and repeating the old cancellation cannot erase it.');
