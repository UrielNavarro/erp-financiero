-- =====================================================================
-- ERP Financiero Modular: datos de demostración (100 % ficticios)
--
-- Uso: SOLO en una base local de pruebas.
-- Requisito: arrancar la aplicación al menos una vez antes de ejecutar
-- este script, para que Hibernate haya creado las tablas.
--
-- Puede ejecutarse más de una vez: no duplica registros existentes.
-- Las fechas son relativas al día de ejecución.
-- =====================================================================

SET NAMES utf8mb4;
USE erp_financiero;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- 1. Usuario de prueba
--    Correo:     demo@example.com
--    Contraseña: Demo1234!
--
--    AJUSTAR SI CAMBIA EL ENCODER: el hash siguiente es BCrypt (costo 10),
--    compatible con el BCryptPasswordEncoder definido en SecurityConfig.
--    Nunca guardar la contraseña en texto plano.
-- ---------------------------------------------------------------------
INSERT IGNORE INTO usuarios (nombre, correo, contrasenia, activo)
VALUES ('Usuario Demo', 'demo@example.com',
        '$2b$10$dJN81aRLhgvi5QVs4bY0CeraWsI/PdPJqvLTGCGMnkxyHc9.UeEjK', 1);

SET @usuario := (SELECT id FROM usuarios WHERE correo = 'demo@example.com');

-- ---------------------------------------------------------------------
-- 2. Proveedores (nombres, RFC, correos y teléfonos inventados)
--    El último está inactivo para demostrar la baja lógica: conserva
--    su historial de compras.
-- ---------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS seed_proveedores;
CREATE TEMPORARY TABLE seed_proveedores (
    nombre       VARCHAR(150),
    rfc          VARCHAR(13),
    razon_social VARCHAR(200),
    telefono     VARCHAR(20),
    correo       VARCHAR(100),
    activo       TINYINT
);

INSERT INTO seed_proveedores VALUES
('Papelería Nébula',       'PNE200115AA1',  'Papelería Nébula de Ejemplo S.A. de C.V.',   '5550000001', 'ventas@nebula.example.com',    1),
('Cómputo Andrómeda',      'CAN190320BB2',  'Cómputo Andrómeda de Ejemplo S.A. de C.V.',  '5550000002', 'facturas@andromeda.example.com', 1),
('Redes Boreal',           'RBO180710CC3',  'Redes Boreal Ficticias S. de R.L.',          '5550000003', 'contacto@boreal.example.com',  1),
('Seguridad Halcón Azul',  'SHA210905DD4',  'Seguridad Halcón Azul Demo S.A. de C.V.',    '5550000004', 'admin@halcon.example.com',     1),
('Ferretería El Engrane',  'FEE170225EE5',  'Comercial El Engrane de Prueba S.A.',        '5550000005', 'caja@engrane.example.com',     1),
('Mensajería Cometa',      'MCO220418FF6',  'Mensajería Cometa Demo S.A. de C.V.',        '5550000006', 'cobranza@cometa.example.com',  1),
('Muebles Arrecife',       'MAR160830GG7',  'Muebles Arrecife Ficticios S.A.',            '5550000007', 'pedidos@arrecife.example.com', 1),
('Laura Ejemplo Pérez',    'EEPL850101HH8', 'Laura Ejemplo Pérez',                        '5550000008', 'laura@example.com',            1),
('Limpieza Brisa Clara',   'LBC230612JJ9',  'Limpieza Brisa Clara Demo S.A. de C.V.',     '5550000009', 'hola@brisa.example.com',       1),
('Energía Solsticio',      'ESO150303KK1',  'Energía Solsticio de Ejemplo S.A.',          '5550000010', 'soporte@solsticio.example.com', 0);

INSERT INTO proveedores
    (nombre, rfc, razon_social, telefono, correo,
     activo, version, creado_por_id, fecha_creacion)
SELECT s.nombre, s.rfc, s.razon_social, s.telefono, s.correo,
       s.activo, 0, @usuario, NOW()
FROM seed_proveedores s
LEFT JOIN proveedores p ON p.rfc = s.rfc
WHERE p.id IS NULL;

-- ---------------------------------------------------------------------
-- 3. Compras
--    Reglas que respetan estos datos (las mismas que aplica CompraService):
--      PUE: la fecha límite es la fecha de emisión.
--      PPD: la fecha límite es igual o posterior a la emisión.
--      PAGADA: tiene fecha de pago entre la emisión y hoy.
--      PENDIENTE y CANCELADA: sin fecha de pago.
--      IVA de 16, 8 o 0; si está exento, el porcentaje es 0.
--      Folio único por proveedor.
--
--    dias:    antigüedad de la emisión respecto a hoy
--    credito: días de plazo (0 en PUE)
--    pago:    días entre la emisión y el pago (NULL si no está pagada)
-- ---------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS seed_compras;
CREATE TEMPORARY TABLE seed_compras (
    folio    VARCHAR(50),
    rfc      VARCHAR(13),
    dias     INT,
    subtotal DECIMAL(15,2),
    exento   TINYINT,
    pct      DECIMAL(5,2),
    metodo   VARCHAR(30),
    forma    VARCHAR(30),
    estatus  VARCHAR(30),
    credito  INT,
    pago     INT,
    notas    VARCHAR(500)
);

INSERT INTO seed_compras VALUES
-- Pendientes dentro de plazo
('CA-1042', 'CAN190320BB2',    5, 18450.00, 0, 16, 'PPD', 'POR_DEFINIR',       'PENDIENTE', 30, NULL, 'Equipo de cómputo para ventas'),
('RB-0318', 'RBO180710CC3',   11,  9320.50, 0, 16, 'PPD', 'POR_DEFINIR',       'PENDIENTE', 30, NULL, 'Cableado y conectores'),
('MA-0077', 'MAR160830GG7',   18, 12600.00, 0, 16, 'PPD', 'POR_DEFINIR',       'PENDIENTE', 45, NULL, 'Escritorios'),
-- Pendientes vencidas
('SH-2201', 'SHA210905DD4',   52, 22780.00, 0, 16, 'PPD', 'POR_DEFINIR',       'PENDIENTE', 30, NULL, 'Cámaras de videovigilancia'),
('CA-0987', 'CAN190320BB2',   75,  7640.00, 0, 16, 'PPD', 'POR_DEFINIR',       'PENDIENTE', 45, NULL, 'Monitores'),
-- Pagadas y canceladas, distribuidas en el último año
('PN-5510', 'PNE200115AA1',    2,  1280.00, 0, 16, 'PUE', 'EFECTIVO',          'PAGADA',     0,  0,   'Papelería de oficina'),
('MC-0891', 'MCO220418FF6',    8,   640.00, 0, 16, 'PUE', 'TARJETA_DEBITO',    'PAGADA',     0,  0,   'Envíos locales'),
('LB-0142', 'LBC230612JJ9',   15,  2100.00, 0, 16, 'PUE', 'TRANSFERENCIA',     'PAGADA',     0,  0,   'Insumos de limpieza'),
('A-000231', 'EEPL850101HH8', 24,  4500.00, 1,  0, 'PUE', 'CHEQUE_NOMINATIVO', 'PAGADA',     0,  0,   'Servicio exento de IVA'),
('FE-7782', 'FEE170225EE5',   33,  3185.75, 0, 16, 'PUE', 'TARJETA_CREDITO',   'PAGADA',     0,  0,   'Herramienta'),
('RB-0290', 'RBO180710CC3',   47, 15890.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    30, 21,   'Switches y puntos de acceso'),
('PN-5388', 'PNE200115AA1',   61,   975.40, 0,  8, 'PUE', 'EFECTIVO',          'PAGADA',     0,  0,   'Consumibles'),
('SH-2140', 'SHA210905DD4',   88, 31200.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    60, 45,   'Control de acceso'),
('MC-0815', 'MCO220418FF6',  104,   820.00, 0, 16, 'PUE', 'EFECTIVO',          'CANCELADA',  0, NULL, 'Envío duplicado'),
('CA-0921', 'CAN190320BB2',  119, 26400.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    30, 28,   'Laptops'),
('ES-0450', 'ESO150303KK1',  133,  8900.00, 0, 16, 'PUE', 'TRANSFERENCIA',     'PAGADA',     0,  0,   'Instalación eléctrica'),
('FE-7410', 'FEE170225EE5',  147,  2240.00, 0, 16, 'PUE', 'EFECTIVO',          'PAGADA',     0,  0,   'Material eléctrico'),
('MA-0051', 'MAR160830GG7',  162, 17350.00, 0, 16, 'PPD', 'CHEQUE_NOMINATIVO', 'PAGADA',    45, 40,   'Sillas ejecutivas'),
('LB-0098', 'LBC230612JJ9',  180,  1980.00, 0, 16, 'PUE', 'TRANSFERENCIA',     'PAGADA',     0,  0,   'Servicio de limpieza'),
('RB-0215', 'RBO180710CC3',  199, 11475.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    30, 30,   'Cableado estructurado'),
('A-000187', 'EEPL850101HH8',214,  3800.00, 1,  0, 'PUE', 'TRANSFERENCIA',     'PAGADA',     0,  0,   'Servicio exento de IVA'),
('PN-5102', 'PNE200115AA1',  232,  1565.00, 0, 16, 'PUE', 'TARJETA_DEBITO',    'PAGADA',     0,  0,   'Papelería'),
('CA-0803', 'CAN190320BB2',  251, 14990.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    30, 25,   'Impresoras'),
('ES-0402', 'ESO150303KK1',  270,  6420.00, 0, 16, 'PUE', 'CHEQUE_NOMINATIVO', 'PAGADA',     0,  0,   'Mantenimiento'),
('SH-2015', 'SHA210905DD4',  289, 19800.00, 0, 16, 'PPD', 'TRANSFERENCIA',     'PAGADA',    60, 55,   'Alarmas'),
('FE-7055', 'FEE170225EE5',  306,  4310.00, 0, 16, 'PUE', 'TARJETA_CREDITO',   'PAGADA',     0,  0,   'Refacciones'),
('MC-0604', 'MCO220418FF6',  322,  1150.00, 0, 16, 'PUE', 'EFECTIVO',          'PAGADA',     0,  0,   'Paquetería'),
('PN-4920', 'PNE200115AA1',  338,  2045.00, 0,  0, 'PUE', 'EFECTIVO',          'PAGADA',     0,  0,   'Material con tasa 0 %');

INSERT INTO compras
    (folio, rfc_emisor, fecha_emision, observaciones, estatus,
     subtotal, iva_exento, porcentaje_iva, monto_iva, total,
     metodo_pago, forma_pago, fecha_limite, fecha_pago,
     proveedor_id, activo, version, creado_por_id, fecha_creacion)
SELECT s.folio,
       s.rfc,
       DATE_SUB(CURDATE(), INTERVAL s.dias DAY),
       s.notas,
       s.estatus,
       s.subtotal,
       s.exento,
       s.pct,
       ROUND(s.subtotal * s.pct / 100, 2),
       s.subtotal + ROUND(s.subtotal * s.pct / 100, 2),
       s.metodo,
       s.forma,
       DATE_ADD(DATE_SUB(CURDATE(), INTERVAL s.dias DAY), INTERVAL s.credito DAY),
       CASE WHEN s.pago IS NULL THEN NULL
            ELSE LEAST(CURDATE(),
                       DATE_ADD(DATE_SUB(CURDATE(), INTERVAL s.dias DAY), INTERVAL s.pago DAY))
       END,
       p.id,
       1,
       0,
       @usuario,
       NOW()
FROM seed_compras s
JOIN proveedores p ON p.rfc = s.rfc
LEFT JOIN compras c ON c.proveedor_id = p.id AND c.folio = s.folio
WHERE c.id IS NULL;

DROP TEMPORARY TABLE seed_proveedores;
DROP TEMPORARY TABLE seed_compras;

COMMIT;
