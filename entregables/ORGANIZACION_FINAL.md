# Barbería Puma versión final para tesis

## Organización de los paneles

Cada función tiene una ubicación principal por rol. Los resúmenes de Inicio muestran información; las operaciones se realizan desde su sección correspondiente.

| Rol | Sección | Contenido |
|---|---|---|
| Cliente | Inicio | Próxima cita, información de la barbería y único acceso para reservar |
| Cliente | Citas | Reservas activas y cancelación |
| Cliente | Estilos | Catálogo informativo de cortes |
| Cliente | Historial | Citas anteriores, atendidas, canceladas y rechazadas |
| Cliente | Perfil | Datos personales, beneficios y cerrar sesión |
| Barbero | Inicio | Resumen, próxima atención, catálogo y recomendador |
| Barbero | Agenda | Solicitudes, confirmaciones, atenciones sin cita, reprogramación y disponibilidad personal |
| Barbero | Clientes | Historial y preferencias por cliente |
| Barbero | Caja | Cobros, ingresos y comisiones |
| Barbero | Perfil | Datos personales y cerrar sesión |
| Dueño | Inicio | Resumen general, próxima atención, catálogo y recomendador |
| Dueño | Agenda | Agenda general y pestaña de atenciones propias |
| Dueño | Clientes | Consulta de clientes e historial |
| Dueño | Caja | Cobros propios, ventas, comisiones, gastos y resumen de cortes |
| Dueño | Ajustes | Personal, servicios, horarios del negocio, datos y redes, perfil y cerrar sesión |

## Criterios de esta versión

- Una sola paleta de amarillo y dorado, crema y texto oscuro. No hay modo nocturno.
- El cliente no tiene acceso al recomendador facial.
- El recomendador solicita autorización antes de habilitar las fotografías.
- Las sugerencias usan detección facial y reglas de estilos; la elección final corresponde al cliente y al barbero.
- Las citas activas y el historial se separan sin mostrar la misma cita en ambas listas.
- Se eliminó el antiguo formulario de reserva duplicado. Se utiliza un solo flujo de reserva.
- La información de servicios se obtiene de la configuración del negocio, sin limitarla a una lista fija.
- Los formularios de perfil permiten desplazamiento y actualización de datos.

## Instalación para la tesis

Instalar el APK final desde este directorio o ejecutar el proyecto desde Android Studio. Esta entrega es para instalación y presentación; no publica la aplicación en una tienda.

Los accesos sociales usan los enlaces de la configuración de la barbería. Facebook e Instagram tienen valores iniciales facilitados por el usuario. TikTok requiere su enlace si todavía no se configuró.

## Verificación con cuentas reales

Las pruebas automatizadas no sustituyen la comprobación de los permisos de Firebase y de los servicios externos. En un dispositivo conectado, revisar con cuentas autorizadas de cliente, barbero y dueño:

1. Iniciar sesión y comprobar que cada cuenta entra al rol correspondiente.
2. Reservar una cita y comprobar su aceptación y aviso de confirmación.
3. Revisar disponibilidad simultánea, cancelación y reprogramación.
4. Registrar atención, cobrar y consultar el historial y los reportes.
5. Probar notificaciones con la aplicación cerrada y los permisos del teléfono habilitados.
6. Verificar las fotografías, la orientación de cámara y los enlaces sociales en el dispositivo de presentación.

Las capturas de interfaz creadas por pruebas con datos de ejemplo sirven para revisar el diseño; no acreditan operaciones reales del negocio.
