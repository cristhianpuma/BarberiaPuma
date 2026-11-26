import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getMessaging } from 'firebase-admin/messaging';
import { onDocumentCreated } from 'firebase-functions/v2/firestore';
import { notifyNewReservation } from './reservation-notifications.js';

initializeApp();
const db = getFirestore();
const dependencies = {
  getAppointment: async id => (await db.doc(`citas/${id}`).get()).data(),
  getBarber: async uid => (await db.doc(`usuarios/${uid}`).get()).data(),
  getDevices: async uid => (await db.collection(`usuarios/${uid}/dispositivos`).get()).docs.map(document => ({ id: document.id, ...document.data() })),
  send: message => getMessaging().sendEachForMulticast(message),
  removeInvalidDevice: async (uid, device) => {
    const reference = db.doc(`usuarios/${uid}/dispositivos/${device.id}`);
    await db.runTransaction(async transaction => {
      const current = await transaction.get(reference);
      if (current.data()?.token === device.token) transaction.delete(reference);
    });
  }
};

export const avisarNuevaReserva = onDocumentCreated({
  document: 'citas/{citaId}', region: 'us-central1', retry: true,
  minInstances: 0, maxInstances: 2, memory: '256MiB', timeoutSeconds: 60
}, event => notifyNewReservation(event.params.citaId, event.data?.data(), dependencies));
