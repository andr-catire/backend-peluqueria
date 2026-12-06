# API de citas

Todas las rutas van bajo `/api`. Los errores usan el formato único
`{ "error": "CODIGO", "message": "..." }`.

## GET /api/servicios/{servicioId}/estilistas

Público. Lista los estilistas activos que ofrecen el servicio.

- `200`: `[{ "id": 2, "nombre": "...", "email": "..." }]`
- `404`: el servicio no existe o está inactivo.

## GET /api/citas/disponibilidad

Público. Horas libres de un estilista para una fecha y un servicio.

```
?servicioId=1&estilistaId=2&fecha=2026-12-08
```

- `200`: `["09:00", "09:30", ...]` (intervalos de 30 minutos, 09:00–18:00).
- Devuelve `[]` si es domingo, la fecha está fuera de los próximos 7 días o el servicio está inactivo.
- Si llega un cliente autenticado, también descuenta sus citas de ese día.

## POST /api/citas

Solo `CLIENTE` y `ADMIN`. Agenda una cita para la cuenta autenticada.

```json
{ "servicioId": 1, "estilistaId": 2, "fecha": "2026-12-08", "horaInicio": "11:00" }
```

- `201`: cita creada (`CitaRespuesta`).
- `400`: datos inválidos, fecha pasada, domingo, fuera de horario o servicio inactivo.
- `409`: el estilista (`STYLIST_BUSY`) o el cliente (`CLIENT_BUSY`) ya tienen una cita en ese tramo.

## GET /api/citas/mis-citas

Solo `CLIENTE` y `ADMIN`. Historial de citas de la cuenta autenticada, más recientes primero.

## GET /api/citas/del-dia

Solo `ADMIN` y `PERSONAL`. Citas de un día concreto, sin las canceladas.

```
?fecha=2026-12-09&estilistaId=2
```

- `ADMIN`: puede filtrar por `estilistaId`; si se omite, devuelve las citas de toda la peluquería.
- `PERSONAL`: el servidor ignora `estilistaId` y devuelve solo su propia agenda.
- `200`: lista de `CitaRespuesta` ordenada por estilista y hora de inicio.
- `401`: sin sesión.
- `403`: rol `CLIENTE`.

## GET /api/citas/agenda-semanal

Solo `ADMIN` y `PERSONAL`.

```
?fechaInicio=2026-12-07&fechaFin=2026-12-12&estilistaId=2
```

- `ADMIN`: puede filtrar por `estilistaId`; si se omite, devuelve toda la peluquería.
- `PERSONAL`: el servidor ignora `estilistaId` y devuelve solo su propia agenda.
- `200`: lista de `CitaRespuesta` ordenada por fecha y hora.

## PUT /api/citas/{id}

Solo `ADMIN` y `PERSONAL`. Reprograma una cita: cambia fecha, hora de inicio y estilista.
El servicio y el cliente de la cita no cambian.

```json
{ "fecha": "2026-12-09", "horaInicio": "11:00", "estilistaId": 2 }
```

- `200`: cita actualizada (`CitaRespuesta`).
- `400`: `NOT_MODIFIABLE` (cancelada o completada), `PAST_DATE`, `PAST_TIME`,
  `DATE_OUT_OF_RANGE`, `CLOSED_DAY`, `OUT_OF_HOURS`, `INACTIVE_SERVICE`,
  `SERVICE_NOT_OFFERED` o `INACTIVE_STYLIST`.
- `401`: sin sesión.
- `403`: `FORBIDDEN`; `PERSONAL` solo puede mover citas de su agenda y reasignarlas a sí mismo.
- `404`: la cita o el estilista no existen.
- `409`: `STYLIST_BUSY` o `CLIENT_BUSY` en el nuevo tramo.

`CitaRespuesta`:

```json
{
  "id": 99,
  "servicioId": 1,
  "servicioNombre": "Corte",
  "estilistaId": 2,
  "estilistaNombre": "Luis Gómez",
  "clienteId": 5,
  "clienteNombre": "Ana Pérez",
  "fecha": "2026-12-09",
  "horaInicio": "11:00:00",
  "horaFin": "11:30:00",
  "costo": 10.00,
  "estado": "CONFIRMADA"
}
```
