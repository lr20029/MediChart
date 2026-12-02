# MediChart · Android (Java)

Aplicación nativa de Android escrita en **Java** con **XML** y `findViewById`
(sin Kotlin, Compose ni ViewBinding). Es un cliente real del backend MediChart:
toda la información de usuarios, citas y laboratorio se obtiene por HTTP con
**Retrofit + Gson**, y la autenticación usa **JWT (Bearer token)**.

---

## 1. Backend y configuración de la URL

El servicio REST debe estar corriendo en:

```
C:\Users\balmo\Documents\MediChartBackend
```

Arranca el backend (por ejemplo, `.\gradlew.bat bootRun` o desde tu IDE) antes
de usar la app. La ruta base se configura en
`C:\Users\balmo\Documents\MediChartAndroid\gradle.properties`:

```properties
API_BASE_URL=http://10.0.2.2:8085/api/v1/medichart/
```

Gradle inyecta ese valor en `BuildConfig.API_BASE_URL`; no hay direcciones
escritas a mano en el código Java.

### Emulador vs dispositivo físico

- **Emulador de Android Studio:** deja `10.0.2.2` tal cual. Es el alias que el
  emulador usa para referirse al `localhost` de la máquina anfitriona.
- **Dispositivo físico (mismo Wi-Fi):** cambia la IP por la IP de la PC en la
  red local, por ejemplo:

  ```properties
  API_BASE_URL=http://192.168.0.14:8085/api/v1/medichart/
  ```

  La IP debe coincidir con la interfaz en la que el backend escucha (puede ser
  necesario arrancar el servicio con `--server.address=0.0.0.0`).

Tras cambiar `gradle.properties`, haz **Sync Now** en Android Studio o vuelve a
compilar desde la terminal. El manifiesto habilita `INTERNET`,
`usesCleartextTraffic` y una configuración de red que permite HTTP para
`10.0.2.2`, `192.168.0.0/16` y `localhost`.

---

## 2. Cómo abrir y compilar

1. Abre **Android Studio** y selecciona:

   ```
   C:\Users\balmo\Documents\MediChartAndroid
   ```

2. Espera la sincronización de Gradle. El proyecto usa:
   - Android Gradle Plugin **9.4.1**, Gradle **9.6.0**
   - **JDK 21** (fijado en `gradle.properties` y en `gradle/gradle-daemon-jvm.properties`)
   - Java 21, `compileSdk 36`, `targetSdk 34`, `minSdk 26`
   - Retrofit **2.11.0**, OkHttp **4.12.0**, converter Gson
   - Room **2.7.2** y WorkManager **2.10.1** (sincronización offline Fases 1–3)

3. Ejecuta en un emulador o dispositivo físico con el botón ▶.

Desde la terminal:

```powershell
cd C:\Users\balmo\Documents\MediChartAndroid
.\gradlew.bat clean testDebugUnitTest lintDebug assembleDebug --console=plain
```

El APK queda en:

```
app\build\outputs\apk\debug\app-debug.apk
```

### Pruebas sin emulador

Las pruebas JVM (`testDebugUnitTest`) usan Robolectric para inflar los layouts,
verificar formatos de fecha y comprobar el mapeo JSON de los DTO; no necesitan
dispositivo ni red. El reporte está en
`app\build\reports\tests\testDebugUnitTest\index.html`.

> No hay que cambiar `JAVA_HOME`: `org.gradle.java.home` en `gradle.properties`
> apunta a `C:\Program Files\Java\jdk-21.0.10`.

---

## 3. Flujo de autenticación (JWT)

1. `POST auth/login` con `{"user":"correo","pass":"contraseña"}` devuelve
   `{"token":"...", "refreshToken":"...", "expireIn":"1800000",
   "refreshExpiresIn":"604800000", "user":{...}}`.
2. La app guarda ambos tokens y el `id` del usuario en `SharedPreferences`
   (`SessionManager`). **No guarda contraseña en claro**; para login offline guarda una huella local `passwordHash` (`LocalAuth.hash`, SHA-256 con email + contraseña), no la contraseña original.
3. Un interceptor de OkHttp añade `Authorization: Bearer <token>` a todas las
   peticiones, excepto `auth/login`, `auth/refresh` y `users/register`.
4. Si una respuesta es `401`, el authenticador llama a `POST auth/refresh` con el
   refresh token, guarda el par renovado y reintenta la petición original. Si el
   refresh también falla, la operación queda en `NEEDS_AUTH` y hay que iniciar
   sesión de nuevo. `NEEDS_AUTH` abre `Router.openLogin(..., forceOnline=true)`, no auto-resume offline.
5. El registro (`POST users/register`) devuelve el mismo objeto de autenticación
   (access + refresh) y entra directamente con el rol indicado por los chips.
6. `POST auth/logout` envía ambos tokens para invalidarlos en el backend; la app
   `ProfileActivity.finishLogout()` hace `session.clear()` (id, rol, tokens, `lastSyncAt`) tanto si responde como si falla; no borra por completo Room. Esto es distinto del login offline.
7. Al reabrir la app, si `SessionManager.isLoggedIn()` se reanuda sesión:
   - online + token válido se valida con `GET users/me`; si falla sin red se usa `resumeOffline()`, y si falla online se limpia sesión;
   - sin red o sin token se usa `resumeOffline()` con `UserCache`;
   - `FORCE_ONLINE` fuerza login online, por ejemplo `NEEDS_AUTH`.

### Cuentas de demostración

Todas usan la contraseña **`123456`**.

| Rol | Correo |
|---|---|
| Paciente | `paciente@medichart.com` |
| Doctor | `doctor@medichart.com` |
| Enfermero | `enfermera@medichart.com` |
| Laboratorio | `laboratorio@medichart.com` |

También puedes crear una cuenta nueva desde **Crear cuenta** y elegir el tipo
de cuenta (paciente, doctor, enfermero o laboratorio). Si eliges **Doctor** o
**Enfermero**, el botón dice **Siguiente** y se abre una segunda pantalla
**Datos adicionales** donde se pide el número de identificación profesional
(JVPM para doctores, JVPE para enfermeros), la dirección y, solo para doctores,
la especialidad. Esos valores se envían al backend como `code`, `address` y
`specialty`. Pacientes y laboratorios se registran en un solo paso.

Las validaciones se aplican tanto en la app (`Validators`) como en el backend
(Bean Validation y reglas de servicio): correo válido, teléfono de 7 a 15
dígitos —permite `+`, espacios, paréntesis y guiones— e identificación
profesional alfanumérica de al menos 4 caracteres, que además debe ser única
(HTTP 409 si ya está usada). La fecha de nacimiento usa `yyyy-MM-dd`, debe ser
real, no anterior a 1900 y no futura.

Las citas y los horarios solo aceptan fechas y horas futuras; además, los
horarios de un mismo doctor no pueden solaparse (HTTP 409). Los signos vitales
son opcionales, pero si se escriben se validan: presión arterial con formato
`120/80` (sistólica 70–250, diastólica 40–150), temperatura entre 30 y 45 y
frecuencia cardíaca entre 30 y 220. Un registro de tipo `VISITA` debe incluir
descripción o síntomas. En laboratorio, la nota o resultado está limitada a 500
caracteres y es obligatoria al marcar el estado `DISPONIBLE`.

El backend responde HTTP 400 o 409 con `{"message":"..."}` y la app muestra ese
texto en el campo correspondiente o en un aviso.

---

## 4. Pantallas y módulos implementados

**No quedan placeholders en los flujos normales.** Todas las entradas de menú y
accesos rápidos abren módulos reales conectados al backend. La clase
`PlaceholderActivity` se conserva únicamente por compatibilidad, pero ya no es
alcanzable desde la navegación.

### Paneles

- **Paciente:** próxima cita (`appointments/next`), citas de hoy
  (`appointments/counts`) y resultados recientes (`lab-orders/recent`).
- **Doctor:** pacientes y pendientes (`appointments/counts`), exámenes
  (`lab-orders/stats`) y agenda del día (`appointments/agenda`).
- **Enfermero:** tareas y pendientes (`appointments/counts`) y agenda
  (`appointments/agenda`).
- **Laboratorio:** contadores (`lab-orders/stats`) y órdenes recientes
  (`lab-orders/recent`).

### Módulos nuevos

- **Agenda (`AgendaActivity`):** pestañas «Próximas» e «Historial», alta de
  citas, cancelación (`appointments` / `appointments/{id}/cancel`) y, para el
  doctor, acceso a «Mis horarios». Usa `GET appointments?patientId|staffId&from&to`.
- **Agendar cita (`AgendarCitaActivity`):** búsqueda de doctores (paciente) o
  pacientes (doctor/enfermero) con `GET doctors?query=` y `GET patients?query=`;
  el enfermero además elige doctor. Muestra los huecos de
  `GET schedules?doctorId=`, rellena fecha/hora al elegir uno y envía
  `POST appointments` con estado `PENDIENTE`. Rechaza fechas pasadas antes de
  enviar; los conflictos 409 del backend se muestran tal cual.
- **Mis horarios (`ScheduleActivity`, doctor):** `GET schedules`,
  `POST schedules` y `DELETE schedules/{id}`. No permite rangos pasados ni
  horarios que se crucen con otros del mismo doctor.
- **Historial médico (`HistorialMedicoActivity`):** el paciente ve sus propios
  registros; doctor y enfermero buscan pacientes y abren su historial. Usa
  `GET patients?query=` y `GET medical-records?patientId=&type=`. El doctor puede
  borrar registros (`DELETE medical-records/{id}`).
- **Nuevo registro (`MedicalRecordFormActivity`):** `POST medical-records` con
  los cinco tipos (`VISITA`, `DIAGNOSTICO`, `RECETA`, `VACUNA`, `ANTECEDENTE`).
  El formulario de enfermería fuerza `VISITA` y oculta diagnóstico y receta;
  el backend también aplica este permiso. Valida los signos vitales opcionales y
  exige descripción o síntomas cuando el tipo es `VISITA`.
- **Órdenes de laboratorio (`LabOrdersActivity`):** `GET lab-orders/recent` con
  filtros Todos / Pendientes / En proceso / Listos / Disponibles y el indicador
  `authorized`.
- **Detalle de orden (`LabOrderDetailActivity`):** el laboratorio actualiza
  estado y nota con `PUT lab-orders/{id}/result`; paciente y doctor pueden elegir
  laboratorio. La nota está limitada a 500 caracteres y es obligatoria para
  dejar el resultado `DISPONIBLE`.
- **Elegir laboratorio (`SelectLabActivity`):** `GET labs` y
  `PUT lab-orders/{id}/authorize` con `{labName, authorized}` (también permite
  quitar la autorización).
- **Perfil (`ProfileActivity`):** `GET/PUT users/me` con dirección y servicios;
  los roles clínicos muestran además su identificación profesional (`code`).
  La fecha de nacimiento se valida antes de guardar. El cierre de sesión borra
  la sesión local e invalida el JWT en el backend.

### Permisos por rol

| Módulo | Paciente | Doctor | Enfermero | Laboratorio |
|---|---|---|---|---|
| Agenda y agendar citas | Sí (propias, sólo horarios publicados y disponibles) | Sí (propias; hora personalizada si está libre) | Sí (propias; hora personalizada si está libre) | No (redirige a órdenes) |
| Cancelar/reagendar citas | Sí (propias y vigentes; reagenda sólo a horarios disponibles) | Sí (asignadas y vigentes) | Sí (asignadas y vigentes) | No |
| Confirmar/finalizar citas | No (sólo ve el estado) | Sí, si es el profesional asignado (`PENDIENTE → CONFIRMADA → FINALIZADA`) | Sí, si es el profesional asignado (`PENDIENTE → CONFIRMADA → FINALIZADA`) | No |
| Publicar horarios | No | Sí | No | No |
| Ver historial | Sólo el propio | Busca pacientes | Busca pacientes | No |
| Crear registros | No | Todos los tipos | Sólo `VISITA` | No |
| Eliminar registros | No | Sí | No | No |
| Ver órdenes | Sólo propias | Sólo propias | No | Todas |
| Cargar resultados | No | No | No | Sí |
| Autorizar laboratorio | Sí | Sí | No | No |

---

## 5. Estructura del código

```
app/src/main/java/sv/edu/ues/medichart/
├── MediChartApp.java              Application: repositorio, sesión y executor
├── data/remote/
│   ├── ApiService.java            Endpoints Retrofit
│   ├── ApiClient.java             Singleton Retrofit + Gson + OkHttp + JWT
│   ├── AppRepository.java         Callbacks asíncronos para las Activities
│   └── dto/                       POJOs que mapean el JSON del backend
├── ui/
│   ├── auth/                      LoginActivity, RegisterActivity
│   ├── patient/                   PatientDashboardActivity
│   ├── doctor/                    DoctorDashboardActivity, PatientDetailActivity, ScheduleActivity
│   ├── nurse/                     NurseDashboardActivity
│   ├── appointments/              AgendaActivity, AgendarCitaActivity, RescheduleActivity
│   ├── history/                   HistorialMedicoActivity, MedicalRecordFormActivity
│   ├── lab/                       LabDashboardActivity, LabOrdersActivity,
│   │                              LabOrderDetailActivity, SelectLabActivity
│   ├── profile/                   ProfileActivity
│   └── common/                    BaseAuthenticatedActivity, PlaceholderActivity
└── util/
    ├── Formats.java               Fechas y horas en español (epoch millis)
    ├── Role.java / Router.java    Roles y navegación
    ├── SessionManager.java        id de usuario, JWT, refresh y última sincronización
    ├── Statuses.java              Estados → etiquetas y colores
    └── UiUtils.java               Utilidades de interfaz
```

---

## 6. Diseño y notas

- Material 3 (`Theme.Material3.Light.NoActionBar`) con la paleta del prototipo:
  azul `#39608F`, fondos `#F8F9FF`, contenedores `#E7E8EE`.
- Layouts XML con `findViewById`; iconos vectoriales propios y navegación
  inferior por rol.
- Toda la interfaz está en español.
- No hay pagos, telemedicina ni integraciones externas.
- Para depurar las peticiones, OkHttp registra cuerpo y cabeceras con
  `HttpLoggingInterceptor` en nivel `BODY` (incluye el JWT; no usar en producción).

---

## 7. Sincronización sin conexión — Fases 1, 2 y 3

La app funciona con un modelo **local-first**: lee de Room primero y sincroniza
después. Todas las pantallas con datos tienen el banner `sync_banner`; desde
**Perfil → Estado de sincronización** se abre `SyncStatusActivity`.

### Qué hace

- **Caché de lectura:** citas, historial médico, horarios y órdenes de
  laboratorio se muestran aunque no haya red; al reconectar se reemplaza la copia
  del servidor sin borrar las filas pendientes (`id < 0`).
- **Cola de escrituras:** altas de citas, visitas y horarios; cancelación,
  reagendamiento y cambios de estado de citas (`CONFIRMADA`/`FINALIZADA`);
  borrado de registros y horarios (tombstones); autorización de laboratorio;
  carga de resultados y actualización de perfil.
- **Idempotencia:** cada operación lleva un `X-Idempotency-Key` (UUID). El
  backend guarda la clave para citas, registros y horarios, por lo que un reintento
  devuelve el recurso original en vez de crear un duplicado.
- **WorkManager** envía la cola con `NetworkType.CONNECTED` y
  `ExistingWorkPolicy.KEEP` por usuario.
- **Login offline:** `LoginActivity.attemptOfflineLogin(...)` no necesita servidor;
  usa `UserCache` activa + `LocalAuth`, y **no llama `clearTokens()`**. Si ya había
  JWT/refresh, se conservan. Pero **sin token server válido no se sincroniza**; no
  es login online. Un logout `session.clear()` borra tokens; offline login posterior
  sin JWT no puede subir cola sin re-auth.
- **Reconexión automática:** `MediChartApp` registra `ConnectivityManager.NetworkCallback`;
  `onAvailable`/`onCapabilitiesChanged` -> `scheduleSync`.
- `scheduleSync()` exige `userId > 0` **y `session.hasToken()`**; `syncPending()` no
  envía cola sin token. Offline, la cola queda pendiente.
- `SyncRepository` reencola `NEEDS_AUTH` si hay token; `ApiClient` intenta `auth/refresh`.
  Si no, login online + `reenqueueAfterLogin` + `scheduleSync`.
- **No se convierte `session` en “online”;** no hay flag online; se infiere con `NetworkUtils.isOnline` + `hasToken`.
- **Refresh automático:** un 401 renueva access y refresh token y reintenta la
  petición. Si no hay refresh válido, la operación pasa a `NEEDS_AUTH`; al volver
  a iniciar sesión se reencola automáticamente.
- **Control optimista por versión:** horarios, autorización y resultados envían
  `If-Match` con `updatedAt` leído del servidor. Un `409` se marca como
  `CONFLICT` y no se reenvía solo.
- **Resolución visual:** en `SyncStatusActivity` cada cambio afectado se puede
  reintentar, descartar o, en caso de conflicto, pulsar **Usar versión actual**
  para cargar la versión vigente del servidor y reenviar el cambio local.
- **`lastSyncAt`:** se guarda al completar una sincronización y se muestra en el
  banner y en la pantalla de estado.

### Base de datos local

`AppDatabase` (`medichart.db`) está en la **versión 5** y migra sin borrar datos con
`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` y `MIGRATION_4_5`:

| Tabla | Contenido |
|---|---|
| `appointment_cache` | Copia de citas; `id < 0` = pendiente |
| `medical_record_cache` | Copia de registros; `id < 0` = pendiente |
| `schedule_cache` | Copia de horarios; `id < 0` = pendiente |
| `lab_order_cache` | Copia de órdenes; cambios locales optimistas |
| `sync_operations` | Cola con `clientOpId`, payload, entidad, acción, versión esperada, estado e intentos |

Estados de `sync_operations`: `PENDING`, `IN_FLIGHT`, `SYNCED`, `FAILED`,
`NEEDS_AUTH`, `CONFLICT` y `REJECTED`.

### Alcance

Incluye: caché de las cuatro entidades, altas, borrados, cancelaciones,
autorizaciones, resultados, perfil, idempotencia, refresh token, control por
versión, banner, última sincronización y resolución de conflictos.
