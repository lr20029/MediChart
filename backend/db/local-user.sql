-- Usuario local de la aplicacion MediChart. Ejecutar despues de db/script.sql.
CREATE USER IF NOT EXISTS 'dam235'@'localhost' IDENTIFIED BY 'D@m235U35._';
CREATE USER IF NOT EXISTS 'dam235'@'%' IDENTIFIED BY 'D@m235U35._';
GRANT ALL PRIVILEGES ON DBMediChart.* TO 'dam235'@'localhost';
GRANT ALL PRIVILEGES ON DBMediChart.* TO 'dam235'@'%';
FLUSH PRIVILEGES;
