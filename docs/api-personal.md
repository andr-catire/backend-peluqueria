# API de personal
## POST /api/personal
Solo `ADMIN`. Crea una cuenta de estilista.

```json
{"nombre":"...","email":"...","password":"********","serviciosIds":[1,2]}
```

- `201`: estilista creado.
- `400`: datos inválidos (`VALIDATION_ERROR`).
- `401`: sin sesión.
- `403`: sin rol `ADMIN`.
- `404`: algún servicio no existe.
- `409`: correo repetido (`EMAIL_TAKEN`) o servicio inactivo (`INACTIVE_SERVICE`).

## GET /api/personal
Solo `ADMIN`. Lista estilistas activos con sus servicios.

- `200`: lista ordenada por nombre.

## DELETE /api/personal/{id}/desvincular
Solo `ADMIN`. Desactiva la cuenta sin cambiar su rol.

- `204`: cuenta desactivada.
- `409`: citas futuras pendientes o confirmadas (`PENDING_APPOINTMENTS`).

## Errores
```json
{ "error": "CODIGO", "message": "..." }
```

## GET /api/personal/{id}/impacto-eliminacion
Solo `ADMIN`. Resumen previo a eliminar definitivamente a un estilista.

```json
{ "id": 5, "nombre": "Marta", "citasPendientes": 2, "citasTotales": 12, "serviciosSinEstilistas": ["Corte"] }
```

- `citasPendientes`: citas futuras pendientes o confirmadas.
- `citasTotales`: todo el historial de citas que se borrará con el empleado.
- `serviciosSinEstilistas`: servicios activos que quedarían sin ningún estilista que los ofrezca.
- `200`: resumen.
- `404`: el estilista no existe.

## DELETE /api/personal/{id}
Solo `ADMIN`. Elimina **definitivamente** la cuenta del estilista junto con sus citas, agendas y
asistencias. Los servicios quedan activos aunque se queden sin estilistas.

- `200`: `{ "id": 5, "nombre": "Marta", "citasEliminadas": 12, "serviciosSinEstilistas": ["Corte"] }`.
- `401`: sin sesión.
- `403`: sin rol `ADMIN`.
- `404`: el estilista no existe.
