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
--
-- Al actualizar una base de datos creada antes de la columna `authorized`:
--   UPDATE medichart_lab_orders SET authorized = 1;

CREATE DATABASE IF NOT EXISTS DBMediChart
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE DBMediChart;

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
