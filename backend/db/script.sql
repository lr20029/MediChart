-- MediChart: base de datos y esquema inicial.
-- Ejecutar como root (o un usuario con privilegios de creacion):
--   mysql -u root -p < db/script.sql
-- Despues ejecutar db/local-user.sql para crear el usuario de la aplicacion.
--
-- Las cinco tablas (medichart_users, medichart_appointments, medichart_lab_orders,
-- medichart_medical_records y medichart_schedule_slots) las crea/actualiza Hibernate
-- con spring.jpa.hibernate.ddl-auto=update.
-- No insertar hashes bcrypt a mano: el componente DataSeeder crea los usuarios
-- de demostracion con PasswordEncoder al arrancar (solo si la tabla esta vacia).
-- El complemento clinico usa client_op_id estables y busquedas previas: puede
-- ejecutarse sobre una base existente sin borrar, actualizar ni duplicar datos.
-- Hibernate tambien agrega `appointment_id` a medichart_medical_records en las
-- bases anteriores al vinculo entre registros y citas; no hace falta un ALTER.
--
-- Al actualizar una base de datos creada antes de la columna `authorized`:
--   UPDATE medichart_lab_orders SET authorized = 1;
--
-- Al actualizar una base de datos creada antes de la sincronización offline
-- (Fases 1-3), Hibernate agrega las columnas client_op_id y updated_at, pero
-- puede no crear los índices únicos. Ejecutar también:
--   CREATE UNIQUE INDEX IF NOT EXISTS uk_appt_client_op
--     ON medichart_appointments(client_op_id);
--   CREATE UNIQUE INDEX IF NOT EXISTS uk_medrec_client_op
--     ON medichart_medical_records(client_op_id);
--   CREATE UNIQUE INDEX IF NOT EXISTS uk_slot_client_op
--     ON medichart_schedule_slots(client_op_id);

CREATE DATABASE IF NOT EXISTS DBMediChart
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE DBMediChart;

-- Migracion no destructiva de estados historicos. DataSeeder la ejecuta tambien
-- al arrancar, por lo que estos UPDATE son idempotentes y este bloque solo sirve
-- para actualizar una base sin iniciar la aplicacion. No se elimina ninguna cita:
-- se conservan sus ids y sus registros clinicos asociados.
--   COMPLETADA -> FINALIZADA (hubo atencion)
--   NO_ASISTIO -> CANCELADA  (no hubo atencion)
-- El bloque verifica que la tabla exista para poder ejecutar el script completo
-- tambien en una instalacion nueva, donde Hibernate crea el esquema al arrancar.
SET @appointments_exist = (
  SELECT COUNT(*) FROM information_schema.tables
  WHERE table_schema = 'DBMediChart' AND table_name = 'medichart_appointments'
);
SET @migrate_status = IF(@appointments_exist > 0,
  'UPDATE medichart_appointments SET status = ''FINALIZADA'' WHERE status = ''COMPLETADA''',
  'SELECT 1');
PREPARE migrate_status_stmt FROM @migrate_status;
EXECUTE migrate_status_stmt;
DEALLOCATE PREPARE migrate_status_stmt;
SET @migrate_status = IF(@appointments_exist > 0,
  'UPDATE medichart_appointments SET status = ''CANCELADA'' WHERE status = ''NO_ASISTIO''',
  'SELECT 1');
PREPARE migrate_status_stmt FROM @migrate_status;
EXECUTE migrate_status_stmt;
DEALLOCATE PREPARE migrate_status_stmt;

-- Opcional: si se prefiere crear el esquema manualmente en vez de usar ddl-auto,
-- descomentar este bloque (DataSeeder sigue siendo responsable de los datos):
--
-- CREATE TABLE IF NOT EXISTS medichart_users (
--   id INT AUTO_INCREMENT PRIMARY KEY,
--   full_name VARCHAR(150) NOT NULL,
--   email VARCHAR(190) NOT NULL UNIQUE,
--   password VARCHAR(255) NOT NULL,
--   role VARCHAR(30) NOT NULL,
--   phone VARCHAR(30),
--   sex VARCHAR(10),
--   birth_date VARCHAR(30),
--   code VARCHAR(50),
--   blood_type VARCHAR(10),
--   specialty VARCHAR(150),
--   institution VARCHAR(150),
--   active BOOLEAN NOT NULL DEFAULT TRUE
-- ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
--
-- CREATE TABLE IF NOT EXISTS medichart_appointments (
--   id INT AUTO_INCREMENT PRIMARY KEY,
--   patient_id INT NOT NULL,
--   staff_id INT NOT NULL,
--   scheduled_at BIGINT NOT NULL,
--   reason VARCHAR(255),
--   place VARCHAR(255),
--   status VARCHAR(30) NOT NULL,
--   INDEX idx_appt_staff_time (staff_id, scheduled_at),
--   INDEX idx_appt_patient_time (patient_id, scheduled_at)
-- ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
--
-- CREATE TABLE IF NOT EXISTS medichart_lab_orders (
--   id INT AUTO_INCREMENT PRIMARY KEY,
--   patient_id INT NOT NULL,
--   ordered_by_id INT NOT NULL,
--   exam_name VARCHAR(150) NOT NULL,
--   status VARCHAR(30) NOT NULL,
--   note VARCHAR(500),
--   lab_name VARCHAR(150),
--   created_at BIGINT NOT NULL,
--   INDEX idx_lab_patient_time (patient_id, created_at),
--   INDEX idx_lab_doctor (ordered_by_id),
--   INDEX idx_lab_status (status)
-- ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
