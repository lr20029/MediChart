# MediChart Backend

REST backend for the MediChart Android app. Spring Boot 4.1.1, Spring Security + JWT (jjwt 0.9.1),
MariaDB, Java 17, Lombok. The Java package remains `edu.sv.ues.dam235.apirestdemo`.

## Requirements

- JDK 17 or newer
- MariaDB 10.x running on `localhost:3306` (or set `DB_URL`)
- Maven Wrapper included in the repo (`mvnw.cmd` / `./mvnw`)

## Setup

1. Create the database and the application user as a MariaDB admin:

   ```sql
   source db/script.sql
   source db/local-user.sql
   ```

   `script.sql` creates `DBMediChart`; `local-user.sql` creates `dam235` / `D@m235U35._` and grants
   privileges on `DBMediChart.*`. Hibernate (`spring.jpa.hibernate.ddl-auto=update`) creates the
   five tables: `medichart_users`, `medichart_appointments`, `medichart_lab_orders`,
   `medichart_medical_records` and `medichart_schedule_slots`.
   Do **not** insert password hashes manually — the seeder uses `PasswordEncoder`.

2. Build and run:

   ```powershell
   .\mvnw.cmd -q -DskipTests package
   .\mvnw.cmd spring-boot:run
   ```

   The server listens on port **8085** with context path **/api/v1/medichart**.

3. On first start, `DataSeeder` fills an empty database with 13 users, 13 appointments,
   27 lab orders (all authorized), 13 medical records and 9 schedule slots. Existing databases
   receive only missing clinical workflow fixtures with stable idempotency keys; no rows are
   deleted or overwritten. It also normalizes legacy appointment statuses
   (`COMPLETADA → FINALIZADA`, `NO_ASISTIO → CANCELADA`) keeping the same ids.

## Base URL

| Client | Base URL |
| --- | --- |
| Browser / localhost | `http://localhost:8085/api/v1/medichart` |
| Android emulator | `http://10.0.2.2:8085/api/v1/medichart/` |

## Environment variables (defaults in `application.properties`)

| Variable | Default | Purpose |
| --- | --- | --- |
| `SERVER_PORT` | `8085` | HTTP port |
| `SERVER_CONTEXT_PATH` | `/api/v1/medichart` | Context path |
| `JWT_SECRET` | dev-only key over 32 chars | HS256 signing key; override in production |
| `JWT_EXPIRE_MS` | `1800000` | Token lifetime in milliseconds (30 min) |
| `DB_URL` | `jdbc:mariadb://localhost:3306/DBMediChart` | JDBC URL |
| `DB_USER` | `dam235` | DB user |
| `DB_PASSWORD` | `D@m235U35._` | DB password |

## Authentication

Send `Authorization: Bearer <token>` on every endpoint except `POST auth/login`,
`POST auth/refresh` and `POST users/register`. Tokens carry an `authorities` claim
`ROLE_<ROLE>` and a `tokenType` claim (`access` or `refresh`); the filter restores
authorities into the Spring Security context. Invalid, expired or logged-out tokens get **401**.
Logout keeps an in-memory blacklist (restarting the server clears it).

All four roles (`PACIENTE`, `DOCTOR`, `ENFERMERO`, `LABORATORIO`) can read appointments, users and
lab orders. Path-level role gates live in `SecurityConfig`; ownership and action-specific rules
live in the services, which read the authenticated principal via `CurrentUser`.

## Endpoints

All paths below are relative to the base URL.

| Method | Path | Auth | Request | Success |
| --- | --- | --- | --- | --- |
| POST | `/auth/login` | no | `{"user":"...","pass":"..."}` | `200 TokenDTO` (access + refresh); `401` on bad credentials |
| POST | `/auth/refresh` | no | `{"refreshToken":"..."}` | `200 TokenDTO` with a new access **and** refresh token; `401` if invalid |
| POST | `/auth/logout` | yes | `Authorization: Bearer <token>` and optional `{"refreshToken":"..."}` | `200` / `500`; invalidates both tokens |
| POST | `/users/register` | no | `RegisterDTO` | `201 TokenDTO` (logs in immediately); `409` if email exists |
| GET | `/users/me` | yes | — | `200 UserDTO` (now includes `address`, `services`) |
| PUT | `/users/me` | yes | `ProfileUpdateDTO` | `200 UserDTO`; `409` if email belongs to another user |
| GET | `/doctors?query=<text>` | any role | optional case-insensitive query | `200` array of `USER_SUMMARY` (role `DOCTOR`), blank query = all |
| GET | `/patients?query=<text>` | any role | optional case-insensitive query | `200` array of `USER_SUMMARY` (role `PACIENTE`) |
| GET | `/labs` | any role | — | `200` array of `USER_SUMMARY` (role `LABORATORIO`) |
| GET | `/appointments` | any role | `?patientId=&staffId=&from=&to=` (epoch millis, all optional) | `200` array of `APPOINTMENT_DTO`, `scheduledAt` ASC |
| GET | `/appointments/agenda` | yes | `?staffId=&from=&to=` (epoch millis) | `200` array of `{id,scheduledAt,patientName,reason,status}` |
| GET | `/appointments/next` | yes | `?patientId=&from=` (epoch millis) | `200` `{id,scheduledAt,doctorName,specialty,place,status}` or `204` |
| GET | `/appointments/counts` | yes | `?staffId=&from=&to=&patientId=` | `200` `{total,pending,patientTotal}`; missing params count as `0` |
| POST | `/appointments` | any role except `LABORATORIO` | `AppointmentCreateDTO`, optional `X-Idempotency-Key` | `201 APPOINTMENT_DTO` in `PENDIENTE`; `409` on double-booking/unavailable slot; patients must use a published available slot; replays return the original row |
| PUT | `/appointments/{id}/reschedule` | own patient or assigned `DOCTOR`/`ENFERMERO`; no `LABORATORIO` | `AppointmentRescheduleDTO` | `200 APPOINTMENT_DTO`; patients must use a published available slot; `400/403/404/409` on invalid requests |
| PUT | `/appointments/{id}/status` | assigned `DOCTOR` or `ENFERMERO` | `{"status":"CONFIRMADA"}` or `{"status":"FINALIZADA"}` | `200 APPOINTMENT_DTO`; only `PENDIENTE → CONFIRMADA → FINALIZADA`; same-state retries are idempotent |
| POST | `/appointments/{id}/cancel` | own patient (vigente/futura) or assigned `DOCTOR`/`ENFERMERO`; no `LABORATORIO` | — | `200` updated appointment JSON (`CANCELADA`); `404` if absent; `409` if finalized |
| GET | `/medical-records?patientId=&type=` | `PACIENTE`, `DOCTOR`, `ENFERMERO` | both optional; patients are always restricted to their own id | `200` array of `MEDICAL_RECORD_DTO`, newest first |
| POST | `/medical-records` | `DOCTOR`, `ENFERMERO` | `MEDICAL_RECORD_CREATE`, optional `X-Idempotency-Key` | `201 MEDICAL_RECORD_DTO`; `403` for patients/labs; `400` for invalid type; replays return the original row |
| DELETE | `/medical-records/{id}` | `DOCTOR` | — | `204`; `403` otherwise; `404` if missing |
| GET | `/schedules?doctorId=` | any role | optional | `200` array of `SCHEDULE_DTO`, `startAt` ASC |
| POST | `/schedules` | `DOCTOR` | `{doctorId,startAt,endAt}`, optional `X-Idempotency-Key` | `201 SCHEDULE_DTO`; `403` if not own id; `400` if `endAt <= startAt`; replays return the original row |
| DELETE | `/schedules/{id}` | `DOCTOR` | optional `If-Match: <updatedAt>` | `204` if owner; `403` otherwise; `404` if missing; `409` if version is stale |
| GET | `/lab-orders/stats` | yes | `?doctorId=&since=` (epoch millis) | `200` `{pending,inProcess,recent}`, authorized orders only |
| GET | `/lab-orders/recent` | yes | `?limit=&patientId=&doctorId=` | `200` array of `LabOrderDTO`, authorized orders only |
| PUT | `/lab-orders/{id}/authorize` | `PACIENTE` (owner) or `DOCTOR` | `{"labName":"Laboratorio Central","authorized":true}`, optional `If-Match: <updatedAt>` | `200 LabOrderDTO`; `403` for labs; `404` if missing; `409` if version is stale |
| PUT | `/lab-orders/{id}/result` | `LABORATORIO` only | `{"status":"LISTO","note":"..."}`, optional `If-Match: <updatedAt>` | `200 LabOrderDTO`; `403` if not lab or order unauthorized; `404` if missing; `409` if version is stale |

### Sincronización offline (Fases 1–3)

`POST /appointments`, `POST /medical-records` y `POST /schedules` aceptan el
header opcional `X-Idempotency-Key` (máximo 64 caracteres). El valor se guarda en
`client_op_id` con un índice único. Si el mismo header se envía dos veces, el
servidor devuelve el recurso creado originalmente con HTTP `201` en vez de
insertar un duplicado. El reintento solo se permite al usuario relacionado con
la cita (paciente o personal) o al creador del registro/horario; otros usuarios
reciben `403`. Los errores de validación se evalúan antes de guardar, por lo que
la cola del móvil no salta las reglas clínicas ni de rol.

Los horarios y las órdenes de laboratorio tienen `updatedAt`. Las operaciones
`DELETE /schedules/{id}`, `PUT /lab-orders/{id}/authorize` y
`PUT /lab-orders/{id}/result` aceptan `If-Match: <updatedAt>`: si la versión no
coincide con la del servidor, responden `409` con un mensaje en español para que
el cliente pueda mostrar el conflicto. Si el header se omite o es `0`, la
comprobación no se aplica (compatibilidad con clientes antiguos).

`POST /auth/refresh` rota el par de tokens; el refresh token anterior sigue siendo
válido hasta expirar porque no se añade a la blacklist. `/auth/logout` invalida
el access y el refresh que recibe.

En bases creadas antes de estas fases, Hibernate añade `client_op_id` y
`updated_at`; si no crea los índices, ejecutar el SQL indicado en `db/script.sql`.
Las filas antiguas tienen `updatedAt = 0`, lo que desactiva el control de versión
para esos registros.

### DTO shapes

`TokenDTO` = `{"token":"...","refreshToken":"...","expireIn":"1800000","refreshExpiresIn":"604800000","msj":null,"user":{UserDTO}}`.

`UserDTO` = `{id,fullName,email,phone,sex,birthDate,code,bloodType,specialty,institution,role,active,address,services}`.
`role` is one of `PACIENTE`, `DOCTOR`, `ENFERMERO`, `LABORATORIO`. The password is never serialized.

`RegisterDTO` = `{fullName,email,password,phone,role,sex,birthDate,code,specialty,institution,address,services}`.

`ProfileUpdateDTO` = `{fullName,email,phone,birthDate,address,services}` (non-null fields are applied).

`USER_SUMMARY` = `{id,fullName,email,phone,code,role,specialty,institution,address,services}`.
Returned by `/doctors`, `/patients` and `/labs`; the search matches `fullName`, `email`, `code`
and `specialty` case-insensitively.

`APPOINTMENT_DTO` = `{id,patientId,staffId,scheduledAt,patientName,staffName,specialty,reason,place,status}`.

`MEDICAL_RECORD_DTO` = `{id,patientId,patientName,appointmentId,createdById,createdByName,type,title,description,bloodPressure,temperature,heartRate,symptoms,notes,diagnosis,prescription,createdAt}`.

`MEDICAL_RECORD_CREATE` = `{patientId,appointmentId,type,title,description,bloodPressure,temperature,heartRate,symptoms,notes,diagnosis,prescription}`.
`createdAt` is assigned by the server. Valid `type` values: `VISITA`, `DIAGNOSTICO`, `RECETA`,
`VACUNA`, `ANTECEDENTE`. `title` is required; visits require description or symptoms, diagnoses
require `diagnosis`, and prescriptions require `prescription`. `ENFERMERO` may only create
`VISITA` entries and their `diagnosis` and `prescription` are always returned as `null`. Only
`DOCTOR` can delete records.

`SCHEDULE_DTO` = `{id,doctorId,doctorName,startAt,endAt,status,updatedAt}` (`status` is `DISPONIBLE` or `OCUPADO`; patients can book only `DISPONIBLE`).

`LabOrderDTO` = `{id,patientId,orderedById,patientName,examName,status,note,orderedByName,labName,createdAt,authorized,updatedAt}`.

Status vocabularies:

- Appointments: the supported workflow is `PENDIENTE → CONFIRMADA → FINALIZADA`, with
  `CANCELADA` for cancelled appointments. Only the assigned professional (`DOCTOR` or
  `ENFERMERO`) can confirm or finalize; patients only read the status. On startup
  `DataSeeder` migrates legacy `COMPLETADA` to `FINALIZADA` and `NO_ASISTIO` to
  `CANCELADA` without deleting rows, and no new transition to those legacy values is
  exposed. Only `CONFIRMADA` is returned by `appointments/next`. `CANCELADA`
  appointments do not block double-booking checks.
- `create` and `reschedule` take a pessimistic write lock on the schedule slot that
  contains the target time, so two simultaneous bookings on the same professional wait
  for each other and the second receives `409` instead of duplicating the slot.
- Lab orders: `PENDIENTE`, `EN_PROCESO`, `LISTO`, `DISPONIBLE`.
- Medical records: `VISITA`, `DIAGNOSTICO`, `RECETA`, `VACUNA`, `ANTECEDENTE`.

`appointments/counts`: `total` and `pending` use `staffId` + `[from,to)`; `patientTotal` uses
`patientId` + the same range.

`lab-orders/stats`: `pending` and `inProcess` are global counts by status. `recent` counts orders
created at/after `since`; **when `doctorId` is supplied, `recent` is narrowed to that doctor's
orders** (`pending`/`inProcess` stay global). `since` defaults to the last 7 days when omitted.
Unauthorized orders are excluded from all three counters.

### Error responses

Errors raised by services and role checks are JSON with a single `message` field, for example:

```json
{"message":"El paciente ya tiene una cita en ese horario"}
```

`409` double-booking messages are exactly `El paciente ya tiene una cita en ese horario` and
`El personal ya tiene una cita en ese horario`. Other documented messages include
`No tienes permiso para crear registros médicos` (403),
`Orden no autorizada para este laboratorio` (403) and
`El horario debe terminar después de iniciar` (400).

## Demo accounts

All seeded users share password **`123456`**.

| Email | Role | Name |
| --- | --- | --- |
| `paciente@medichart.com` | PACIENTE | Paciente Demo |
| `doctor@medichart.com` | DOCTOR | Dra. Lucia Morales (Medicina interna) |
| `enfermera@medichart.com` | ENFERMERO | Enf. Carlos Ruiz |
| `laboratorio@medichart.com` | LABORATORIO | Laboratorio Central |
| `ana@medichart.com` | PACIENTE | Ana Perez |
| `juan@medichart.com` | PACIENTE | Juan Lopez |
| `maria@medichart.com` | PACIENTE | Maria Silva |
| `pedro@medichart.com` | PACIENTE | Pedro Ramirez |
| `sofia@medichart.com` | PACIENTE | Sofia Cruz |
| `dr.martinez@medichart.com` | DOCTOR | Dr. Andres Martinez |
| `dra.garcia@medichart.com` | DOCTOR | Dra. Elena Garcia |
| `enf.rojas@medichart.com` | ENFERMERO | Enf. Lucia Rojas |
| `lab.sur@medichart.com` | LABORATORIO | Laboratorio Sur |

Seed highlights: the main doctor has 3 appointments today (2 pending), the nurse has 3 tasks
today (2 pending), and the lab has 14 `PENDIENTE` + 5 `EN_PROCESO` orders (9 created in the last
7 days). The dataset also includes 13 medical records and 9 schedule slots. The idempotent
clinical complement links a visit, diagnosis and prescription to a finalized appointment and
adds pending, confirmed and available examples without modifying existing rows.

## Notes / caveats

- Changing the e-mail via `PUT /users/me` does not rewrite an already issued JWT; the client
  should log in again with the new e-mail.
- The logout blacklist is in-memory only (per JVM).
- The `authorized` column is new. Databases created before this version need a one-time
  `UPDATE medichart_lab_orders SET authorized = 1;` so their old orders become visible to labs.
  Fresh databases are seeded with `authorized=true`.
- `ApirestdemoApplicationTests` is `@Disabled` because a full `@SpringBootTest` context needs a
  reachable MariaDB at startup. Remove `@Disabled` (or point `DB_URL` at a test database) to run it.
- `http/requests.http` contains ready-to-run examples for the IntelliJ HTTP client.
