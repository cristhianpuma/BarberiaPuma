package com.example.barberia_puma

import org.junit.Assert.*
import org.junit.Test

class ClientReminderPlanTest {
    private val now = 1_800_000_000_000L
    private val hour = 60L * 60 * 1000

    @Test fun futureReservationSchedulesDayAndHourBeforeIt() {
        val start = now + 48 * hour
        assertEquals(listOf(start - 24 * hour, start - hour), planRecordatoriosCliente(start, now).map { it.instante })
    }
    @Test fun sameDayBookingSkipsThePastDayReminder() {
        val plan = planRecordatoriosCliente(now + 2 * hour, now)
        assertEquals(1, plan.size)
        assertEquals(now + hour, plan.single().instante)
    }
    @Test fun shortNoticeConfirmationStillGetsAnUpcomingReminder() {
        assertEquals(now + 30 * 60_000, planRecordatoriosCliente(now + 45 * 60_000, now).single().instante)
        val close = planRecordatoriosCliente(now + 10 * 60_000, now).single()
        assertTrue(close.instante > now && close.instante < now + 10 * 60_000)
    }
    @Test fun pastAndImminentlyPastAppointmentsHaveNoReminder() {
        assertTrue(planRecordatoriosCliente(now, now).isEmpty())
        assertTrue(planRecordatoriosCliente(now - hour, now).isEmpty())
        assertTrue(planRecordatoriosCliente(now + 500, now).isEmpty())
    }
    @Test fun canceledRescheduledOrAnotherAccountsAppointmentsAreNeverValid() {
        val appointment = CitaBarberia(clienteUid = "cliente", estado = "confirmada", inicioMillis = now + hour)
        assertTrue(recordatorioClienteVigente(appointment, "cliente", now + hour, now))
        assertFalse(recordatorioClienteVigente(appointment.copy(estado = "cancelada"), "cliente", now + hour, now))
        assertFalse(recordatorioClienteVigente(appointment.copy(estado = "pendiente"), "cliente", now + hour, now))
        assertFalse(recordatorioClienteVigente(appointment, "otro", now + hour, now))
        assertFalse(recordatorioClienteVigente(appointment, null, now + hour, now))
        assertFalse(recordatorioClienteVigente(appointment, "cliente", now + 2 * hour, now))
        assertFalse(recordatorioClienteVigente(appointment, "cliente", now + hour, now + 2 * hour))
    }
    @Test fun reminderContainsTheActualServiceTimeAndBarber() {
        val appointment = CitaBarberia(servicioNombre = "Corte clásico + Perfilación de barba", fecha = "30/11/2026", hora = "15:00", barberoNombre = "Criss")
        val detail = detalleRecordatorioCliente(appointment)
        assertTrue(detail.contains(appointment.servicioNombre))
        assertTrue(detail.contains("30/11/2026"))
        assertTrue(detail.contains("3:00 PM"))
        assertTrue(detail.contains("Criss"))
    }
}
