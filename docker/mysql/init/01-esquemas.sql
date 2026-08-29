-- Se ejecuta una sola vez, cuando el volumen de MySQL esta vacio.
--
-- Cada microservicio tiene su propio esquema y su propio usuario, con permisos unicamente sobre
-- ese esquema. Asi la separacion no depende de la buena voluntad del codigo: aunque un servicio
-- intentara leer las tablas de otro, el motor se lo impide.

CREATE DATABASE IF NOT EXISTS transport_orders
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS transport_drivers
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS transport_assignments
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'orders_app'@'%' IDENTIFIED BY 'orders_app';
CREATE USER IF NOT EXISTS 'drivers_app'@'%' IDENTIFIED BY 'drivers_app';
CREATE USER IF NOT EXISTS 'assignments_app'@'%' IDENTIFIED BY 'assignments_app';

GRANT ALL PRIVILEGES ON transport_orders.* TO 'orders_app'@'%';
GRANT ALL PRIVILEGES ON transport_drivers.* TO 'drivers_app'@'%';
GRANT ALL PRIVILEGES ON transport_assignments.* TO 'assignments_app'@'%';

FLUSH PRIVILEGES;
