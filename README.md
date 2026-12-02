# MediChart

Proyecto académico DAM: aplicación **Android nativa en Java/XML** conectada a una **API REST Spring Boot + MariaDB** para historial médico, citas, agenda, horarios y laboratorio.

Este repositorio contiene únicamente:

```text
MediChartRepo/
├─ android/     # app Android (Java, XML, Retrofit, Gson, JWT)
├─ backend/     # API Spring Boot 4.1.1 + MariaDB
├─ .gitignore
└─ README.md
```

El prototipo visual de React no está incluido.

---

## Requisitos generales

| Herramienta | Versión recomendada |
| --- | --- |
| JDK | **Android/JBR 21; backend Java 17** |
| Android Studio | **Narwhal 2025.2 o posterior** |
| Android SDK Platform | **API 36** (`compileSdk = 36`) |
| Gradle | **9.6.0** (se descarga con el wrapper) |
| Maven | **Wrapper incluido** (`mvnw.cmd` / `./mvnw`) |
| MariaDB | 10.x / 11.x / 13.x en `localhost:3306` |

En Windows, los AVD instalados son **x86_64** y necesitan aceleración por hardware:

- Activa **Hyper-V** y **Plataforma de hipervisor de Windows (WHPX)**, o
- Instala el **Android Emulator Hypervisor Driver (AEHD)**.

Sin eso el emulador no llega a `adb devices`. También puedes usar un móvil físico con depuración USB.

---

## 1. Backend

### 1.1 Preparar MariaDB

Instala MariaDB y asegúrate de que escuche en `3306`. Luego, desde la carpeta `backend/`, ejecuta como administrador de MariaDB:

```powershell
& "C:\Program Files\MariaDB 13.0\bin\mariadb.exe" -u root -p -e "source db/script.sql; source db/local-user.sql"
```

Si el cliente `mariadb` está en el `PATH`:

```powershell
mariadb -u root -p -e "source db/script.sql; source db/local-user.sql"
```

Esto crea:

- Base de datos `DBMediChart`
- Usuario `dam235` con contraseña `D@m235U35._`
- Permisos para `localhost` y `%`

Las cinco tablas las crea/actualiza Hibernate con `spring.jpa.hibernate.ddl-auto=update`. **No insertes hashes de contraseña a mano**: el componente `DataSeeder` crea el dataset inicial si la tabla de usuarios está vacía y añade después un complemento clínico idempotente que no borra ni sobrescribe datos existentes. Al arrancar también normaliza estados históricos de citas (`COMPLETADA → FINALIZADA`, `NO_ASISTIO → CANCELADA`) conservando los ids y sus registros clínicos.

Si prefieres otro usuario o contraseña, puedes usar variables de entorno en lugar de editar `application.properties`:

```powershell
$env:DB_URL = "jdbc:mariadb://localhost:3306/DBMediChart"
$env:DB_USER = "dam235"
$env:DB_PASSWORD = "TuNuevaClave"
```

### 1.2 Compilar y ejecutar

```powershell
cd backend
.\mvnw.cmd clean test package --no-transfer-progress
java -jar target\medichartbackend-0.0.1-SNAPSHOT.jar
```

Deja esa terminal abierta: al cerrarla se detiene el servidor.

Si quieres dejarlo corriendo en segundo plano:

```powershell
Start-Process -FilePath java -ArgumentList @("-jar","$PWD\target\medichartbackend-0.0.1-SNAPSHOT.jar") -WindowStyle Hidden
```

El backend queda en:

```text
http://localhost:8085/api/v1/medichart
```

### 1.3 Verificar

```powershell
Get-NetTCPConnection -LocalPort 3306,8085 -State Listen
```

Debe mostrar ambos puertos escuchando.

En una base nueva se siembran 13 usuarios, 13 citas, 27 órdenes de laboratorio, 13 registros médicos y 9 horarios. En una base existente solo se agregan los complementos clínicos que falten, identificados por claves estables; no se reinicia ni se sobrescribe información.

### 1.4 Cuentas demo

Todas usan la contraseña `123456`:

| Correo | Rol |
| --- | --- |
| `paciente@medichart.com` | Paciente |
| `doctor@medichart.com` | Doctor |
| `enfermera@medichart.com` | Enfermero |
| `laboratorio@medichart.com` | Laboratorio |

Estas cuentas **ya no aparecen como botones en la pantalla de login**; debes escribir el correo manualmente.

### 1.5 Variables principales

| Variable | Valor por defecto |
| --- | --- |
| `SERVER_PORT` | `8085` |
| `SERVER_CONTEXT_PATH` | `/api/v1/medichart` |
| `JWT_SECRET` | clave de desarrollo de 32+ caracteres |
| `JWT_EXPIRE_MS` | `1800000` (30 minutos) |
| `JWT_REFRESH_EXPIRE_MS` | `604800000` (7 días) |
| `DB_URL` | `jdbc:mariadb://localhost:3306/DBMediChart` |
| `DB_USER` | `dam235` |
| `DB_PASSWORD` | `D@m235U35._` |

### 1.6 Endpoints

Todas las rutas se prefijan con `/api/v1/medichart`. Salvo `POST /auth/login`,
`POST /auth/refresh` y `POST /users/register`, requieren el header
`Authorization: Bearer <token>`.
Los timestamps (`scheduledAt`, `startAt`, `endAt`, `from`, `to`, `since`) son
milisegundos epoch (`long`).

| Método | Ruta | Parámetros / cuerpo | Descripción | Acceso |
| --- | --- | --- | --- | --- |
| `POST` | `/auth/login` | `{ "user": "...", "pass": "..." }` | Devuelve access y refresh token más `user` | Público; 401 si falla |
| `POST` | `/auth/refresh` | `{ "refreshToken": "..." }` | Renueva access y refresh token | Público; 401 si es inválido |
| `POST` | `/auth/logout` | Header `Authorization` y cuerpo opcional `{ "refreshToken": "..." }` | Invalida ambos tokens | Autenticado |
| `POST` | `/users/register` | `RegisterDTO` | Crea cuenta y devuelve ambos tokens | Público; 201 / 409 |
| `GET` | `/users/me` | — | Perfil del usuario actual | Autenticado |
| `PUT` | `/users/me` | `ProfileUpdateDTO` | Actualiza perfil | Autenticado; 400 / 409 |
| `GET` | `/doctors` | `query` opcional | Busca doctores | Autenticado |
| `GET` | `/patients` | `query` opcional | Busca pacientes | Autenticado |
| `GET` | `/labs` | — | Lista laboratorios | Autenticado |
| `GET` | `/appointments` | `patientId`, `staffId`, `from`, `to` | Lista citas filtradas | Autenticado |
| `GET` | `/appointments/agenda` | `staffId`, `from`, `to` | Agenda por personal | Autenticado |
| `GET` | `/appointments/next` | `patientId`, `from` | Próxima cita; 204 si no hay | Autenticado |
| `GET` | `/appointments/counts` | `staffId`, `from`, `to`, `patientId` | Contadores de citas | Autenticado |
| `POST` | `/appointments` | `AppointmentCreateDTO` | Crea cita en `PENDIENTE`; pacientes solo en horarios ofertados y disponibles | Autenticado; 400 / 403 / 409 |
| `PUT` | `/appointments/{id}/status` | `{ "status": "CONFIRMADA" }` o `FINALIZADA` | Cambia `PENDIENTE → CONFIRMADA → FINALIZADA` | Solo el profesional asignado (doctor o enfermero); 400 / 403 / 404 / 409 |
| `POST` | `/appointments/{id}/cancel` | — | Cancela una cita vigente | Paciente propia/vigente/futura; `DOCTOR`/`ENFERMERO` asignados; no `LABORATORIO` |
| `PUT` | `/appointments/{id}/reschedule` | `AppointmentRescheduleDTO` | Reagenda; pacientes solo propias a horarios ofertados/disponibles; `DOCTOR`/`ENFERMERO` asignados y libre; no terminal | Autenticado; 400 / 403 / 404 / 409 |
| `GET` | `/schedules` | `doctorId` opcional | Lista horarios | Autenticado |
| `POST` | `/schedules` | `ScheduleCreateDTO`, header opcional `X-Idempotency-Key` | Crea horario; 201; reintentos devuelven el original | Solo `DOCTOR`; 400 / 409 |
| `DELETE` | `/schedules/{id}` | Header opcional `If-Match` | Elimina horario; 204; 409 si la versión cambió | Solo `DOCTOR` |
| `GET` | `/medical-records` | `patientId`, `type` | Lista registros | `PACIENTE`, `DOCTOR`, `ENFERMERO` |
| `POST` | `/medical-records` | `MedicalRecordCreateDTO` | Crea registro; 201 | `DOCTOR` o `ENFERMERO` (solo `VISITA`) |
| `DELETE` | `/medical-records/{id}` | — | Elimina registro; 204 | Solo `DOCTOR` |
| `GET` | `/lab-orders/stats` | `doctorId`, `since` | Contadores de órdenes | Autenticado |
| `GET` | `/lab-orders/recent` | `limit`, `patientId`, `doctorId` | Órdenes recientes | Autenticado |
| `PUT` | `/lab-orders/{id}/authorize` | `{ "labName": "...", "authorized": true }`, header opcional `If-Match` | Asigna/quita laboratorio; 409 si la versión cambió | Autenticado; regla de dueño/tipo |
| `PUT` | `/lab-orders/{id}/result` | `LabResultDTO`, header opcional `If-Match` | Guarda nota/estado del resultado; 409 si la versión cambió | Solo `LABORATORIO` en el servicio |

Cuerpos principales:

- `LoginDTO`: `{ user, pass }`
- `RegisterDTO`: `{ fullName, email, password, phone, role, sex, birthDate, code, specialty, institution, address, services }`
- `ProfileUpdateDTO`: `{ fullName, email, phone, birthDate, address, services }`
- `AppointmentCreateDTO`: `{ patientId, staffId, scheduledAt, reason, place, status }`
- `ScheduleCreateDTO`: `{ doctorId, startAt, endAt }`
- `MedicalRecordCreateDTO`: `{ patientId, appointmentId, type, title, description, bloodPressure, temperature, heartRate, symptoms, notes, diagnosis, prescription }`
- `AuthorizeLabOrderDTO`: `{ labName, authorized }`
- `LabResultDTO`: `{ status, note }`

Valores habituales: tipos de registro `VISITA`, `DIAGNOSTICO`, `RECETA`, `VACUNA`, `ANTECEDENTE`; estados de laboratorio `EN_PROCESO`, `LISTO`, `DISPONIBLE`. El flujo de citas es `PENDIENTE → CONFIRMADA → FINALIZADA`, con `CANCELADA` para cancelaciones; el paciente ve el estado, pero solo el profesional asignado (doctor o enfermero) puede confirmar o finalizar. Las respuestas de error usan JSON con `{"message":"..."}` y HTTP 400/403/409 según el caso.

`POST /appointments`, `POST /medical-records` y `POST /schedules` aceptan el
header opcional `X-Idempotency-Key` (máximo 64 caracteres). Es la base de la
sincronización offline: si un reintento llega con la misma clave, el backend
devuelve el recurso original en vez de crear un duplicado. Solo el usuario
relacionado con la cita, o el creador del registro/horario, puede reproducir esa
operación.

Horarios y órdenes de laboratorio incluyen `updatedAt`. Las operaciones de borrado
y actualización aceptan `If-Match: <updatedAt>`: si el cliente tiene una versión
obsoleta, el backend responde `409` con un mensaje en español.

También hay ejemplos listos para usar en `backend/http/requests.http` y `backend/postman/apirestdemo.postman_collection.json`.

---

## 2. App Android

### 2.1 Abrir en Android Studio

1. `File > Open...`
2. Selecciona la carpeta **`android/`**, no la raíz del repo y no la carpeta `app/`.
3. Acepta el diálogo de confianza.
4. Espera el **Gradle Sync**; la primera vez descarga Gradle 9.6.0.
5. En `File > Project Structure > Gradle JDK`, elige **JBR 21** o un **JDK 21**.
6. En SDK Manager instala **Android 16 (API 36)** y Build-Tools.

`local.properties` no se sube al repo. Android Studio lo genera solo. Si hace falta, créalo dentro de `android/`:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

### 2.2 Configurar la URL del backend

La URL está en `android/gradle.properties`:

```properties
API_BASE_URL=http://10.0.2.2:8085/api/v1/medichart/
```

- `10.0.2.2` funciona **solo desde el emulador** para hablar con el backend en la PC.
- En **móvil físico**, cambia `10.0.2.2` por la IP de la PC en la misma red:

```properties
API_BASE_URL=http://192.168.1.XX:8085/api/v1/medichart/
```

Después vuelve a sincronizar y compilar. Asegúrate de permitir el puerto `8085` en el firewall de Windows.

También es posible usar el backend de otro compañero: pon su IP en vez de `localhost` / `10.0.2.2`.

### 2.3 Compilar

```powershell
cd android
.\gradlew.bat clean testDebugUnitTest lintDebug assembleDebug --console=plain
```

El APK queda en:

```text
android\app\build\outputs\apk\debug\app-debug.apk
```

### 2.4 Ejecutar

1. Elige `Pixel_5` o tu dispositivo físico.
2. Presiona el botón verde **Run** (`Shift+F10`).
3. La app abre `LoginActivity`.

### 2.5 Sincronización sin conexión (Fases 1–3)

La app usa Room + WorkManager para trabajar sin red con citas, historial,
horarios y laboratorio:

- Las cuatro entidades se leen primero de `medichart.db` y se refrescan desde la
  API cuando hay conexión.
- Se encolan altas de citas, visitas y horarios; borrados con tombstone;
  cancelaciones, reagendamientos y cambios de estado de citas; autorización de
  laboratorio; resultados y cambios de perfil.
- Cada envío incluye `X-Idempotency-Key`, así que un reintento nunca duplica la
  cita, el registro ni el horario.
- Si el access token vence, la app renueva automáticamente el par de tokens con
  `POST /auth/refresh` y reintenta. Si el refresh falla, la operación queda en
  `NEEDS_AUTH` y se reanuda al iniciar sesión.
- Horarios y laboratorio envían `If-Match` con `updatedAt`. Un `409` se muestra
  como conflicto en **Perfil → Estado de sincronización**, donde se puede
  reintentar, descartar o cargar la versión actual del servidor.
- El banner avisa de sin conexión, cambios pendientes, conflictos y última
  sincronización.

Detalles y alcance completo en `android/README.md`, sección 7.

---

## 3. Problemas comunes

| Síntoma | Solución |
| --- | --- |
| `Connection refused` al arrancar el backend | MariaDB no está arriba. Inicia MariaDB primero y luego el backend. |
| `SDK location not found` | Crea `android/local.properties` con `sdk.dir=...`. |
| Error de versión de Java en Gradle | Selecciona JDK/JBR 21 en `Gradle JDK`. |
| El emulador no aparece en `adb devices` | Activa WHPX/Hyper-V o instala AEHD. |
| La app no carga datos | Revisa `API_BASE_URL` y que el backend escuche en la IP correcta. |
| No veo las cuentas demo en el login | Escríbelas manualmente; los botones de demo fueron eliminados. |
| El backend arranca pero no hay datos | Los usuarios iniciales solo se crean con la tabla de usuarios vacía. El complemento clínico requiere las cuentas demo principales y conserva todos los datos existentes. |

---

## 4. Subir a GitHub

Crea el repositorio en GitHub **vacío** — sin README, licencia ni `.gitignore` iniciales— y luego:

```powershell
cd C:\Users\balmo\Documents\MediChartRepo
git init
git add .
git status --short
git commit -m "Initial MediChart import"
git branch -M main
git remote add origin https://github.com/TU_USUARIO/TU_REPO.git
git push -u origin main
```

Si el repo de GitHub ya tiene un README inicial, ejecuta antes del push:

```powershell
git pull --allow-unrelated-histories origin main
```

Los directorios `build/`, `target/`, `logs/`, `.gradle/`, `.idea/` y el archivo `local.properties` ya están excluidos por los `.gitignore`.
