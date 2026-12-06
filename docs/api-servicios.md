# API de servicios

## POST /api/servicios
Requiere rol `ADMIN`.

```json
{"nombre":"Corte","precio":25.50,"duracionMinutos":45,"descripcion":"Opcional"}
```

- `201`: creado o reactivado (mismo `id` si estaba inactivo).
- `400`: datos inválidos (`VALIDATION_ERROR`).
- `401`: sin sesión.
- `403`: sin rol `ADMIN`.
- `409`: nombre repetido (`DUPLICATE`).

## GET /api/servicios
Público. Devuelve solo los servicios activos, ordenados por nombre.

- `200`: lista de `ServicioRespuesta`.

## GET /api/servicios/{id}
Público. Devuelve un servicio activo.

- `200`: `ServicioRespuesta`.
- `404`: el servicio no existe o está inactivo (`NOT_FOUND`).

## PUT /api/servicios/{id}
Requiere rol `ADMIN`. Modifica un servicio activo. Acepta dos formatos:

- **JSON** (`application/json`) con el mismo cuerpo de `POST`. La imagen se controla con el
  parámetro de consulta `eliminarImagen` (`true` borra la actual; si se omite, se conserva).
- **multipart/form-data** con la parte `servicio` (JSON), `imagen` opcional y `eliminarImagen`
  opcional. Si llega `imagen`, reemplaza la anterior; si no llega y `eliminarImagen=true`, se borra.

```json
{"nombre":"Corte premium","precio":30.00,"duracionMinutos":60,"descripcion":"Opcional"}
```

- `200`: `ServicioRespuesta` con los datos guardados.
- `400`: datos inválidos (`VALIDATION_ERROR`, `INVALID_IMAGE`, `FILE_TOO_LARGE`).
- `401`: sin sesión.
- `403`: sin rol `ADMIN`.
- `404`: el servicio no existe o está inactivo (`NOT_FOUND`).
- `409`: nombre repetido en otro servicio (`DUPLICATE`).

## DELETE /api/servicios/{id}
Requiere rol `ADMIN`. Elimina definitivamente un servicio.

- `204`: eliminado. También se borran su imagen y su relación con los estilistas.
- `401`: sin sesión.
- `403`: sin rol `ADMIN`.
- `404`: el servicio no existe (`NOT_FOUND`).
- `409`: el servicio tiene citas registradas y no se puede eliminar (`SERVICE_IN_USE`).

## GET /api/servicios/{id}/estilistas
Público. Devuelve los estilistas activos que ofrecen un servicio activo, ordenados por nombre.
La tarjeta de servicio usa esta consulta al abrir sus detalles.

- `200`: lista de `EstilistaResumenRespuesta` (`id`, `nombre`, `email`).
- `404`: el servicio no existe o está inactivo (`NOT_FOUND`).

## Formato de error
```json
{ "error": "CODIGO", "message": "..." }
```
