-- =====================================================================
--  FEM · Fondo de Empleados — Script de la base de datos (MySQL 8)
--  Taller SENA ADSO. Estructura completa (TAREA 1) y datos de prueba (TAREA 2).
--
--  Uso:   mysql -u root -p < sql/fem.sql
--  La aplicación (perfil mysql) usa esta misma base "fem". Si se carga este
--  script, la aplicación NO vuelve a sembrar datos (solo siembra si no hay empleados).
--
--  Los tipos de dato coinciden con lo que genera Hibernate (ids BIGINT),
--  para que spring.jpa.hibernate.ddl-auto=update no tenga que cambiar nada.
--  Fechas de los datos de prueba tomadas con "hoy" = 2026-12-07.
-- =====================================================================

DROP DATABASE IF EXISTS fem;
CREATE DATABASE fem CHARACTER SET utf8mb4;
USE fem;

-- ---------------------------------------------------------------------
--  Parametrización
-- ---------------------------------------------------------------------
CREATE TABLE cargo (
    id_cargo   BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre     VARCHAR(50)   NOT NULL UNIQUE,
    salario    DECIMAL(12,2) NOT NULL
);

CREATE TABLE tipo_prestamo (
    id_tipo    BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre     VARCHAR(30)   NOT NULL UNIQUE,            -- Vehiculo, Libre, Educativo, Libranza
    monto_max  DECIMAL(12,2) NOT NULL,
    plazo_max  INT           NOT NULL CHECK (plazo_max BETWEEN 1 AND 120),
    tasa       DECIMAL(5,2)  NOT NULL                    -- tasa mensual %
);

-- ---------------------------------------------------------------------
--  Empleados y fondo
-- ---------------------------------------------------------------------
CREATE TABLE empleado (
    id_empleado      BIGINT AUTO_INCREMENT PRIMARY KEY,
    documento        VARCHAR(15)   NOT NULL UNIQUE,      -- RN-01
    nombres          VARCHAR(60)   NOT NULL,
    apellidos        VARCHAR(60)   NOT NULL,
    celular          VARCHAR(15)   NOT NULL UNIQUE,      -- RN-01, número de WhatsApp
    correo           VARCHAR(80),
    direccion        VARCHAR(120),
    fecha_nacimiento DATE          NOT NULL,
    cargo_id         BIGINT        NOT NULL,
    salario          DECIMAL(12,2) NOT NULL,
    activo           BOOLEAN       NOT NULL DEFAULT TRUE, -- borrado lógico (RF-04)
    CONSTRAINT fk_emp_cargo FOREIGN KEY (cargo_id) REFERENCES cargo(id_cargo)
);

CREATE TABLE afiliacion (
    id_afiliacion    BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_empleado      BIGINT        NOT NULL UNIQUE,      -- 1 empleado : 1 afiliación
    fecha_afiliacion DATE          NOT NULL,
    aporte_mensual   DECIMAL(12,2) NOT NULL,
    saldo_ahorro     DECIMAL(14,2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_afi_emp FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado)
);

CREATE TABLE aportes (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_empleado BIGINT        NOT NULL,
    valor       DECIMAL(12,2) NOT NULL,
    fecha       DATE          NOT NULL,
    tipo        ENUM('AHORRO_OBLIGATORIO','AHORRO_VOLUNTARIO') NOT NULL,
    CONSTRAINT fk_apo_emp FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado)
);

-- ---------------------------------------------------------------------
--  Préstamos
-- ---------------------------------------------------------------------
CREATE TABLE prestamo (
    id_prestamo      BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_empleado      BIGINT        NOT NULL,
    id_tipo          BIGINT        NOT NULL,
    monto            DECIMAL(12,2) NOT NULL,
    plazo_meses      INT           NOT NULL,
    tasa             DECIMAL(5,2)  NOT NULL,
    cuota_mensual    DECIMAL(12,2) NOT NULL,
    descuenta_nomina BOOLEAN       NOT NULL DEFAULT TRUE,
    estado           VARCHAR(15)   NOT NULL DEFAULT 'solicitado', -- solicitado/aprobado/en_pago/pagado/rechazado
    fecha_solicitud  DATE          NOT NULL,
    CONSTRAINT fk_pre_emp  FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado),
    CONSTRAINT fk_pre_tipo FOREIGN KEY (id_tipo)     REFERENCES tipo_prestamo(id_tipo)
);

CREATE TABLE plan_pago (
    id_plan           BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_prestamo       BIGINT        NOT NULL,
    numero            INT           NOT NULL,
    fecha_vencimiento DATE          NOT NULL,
    valor             DECIMAL(12,2) NOT NULL,   -- cuota
    abono             DECIMAL(12,2) NOT NULL,   -- abono a capital
    interes           DECIMAL(12,2) NOT NULL,
    saldo             DECIMAL(12,2) NOT NULL,   -- saldo después de pagar
    pagada            BOOLEAN       NOT NULL DEFAULT FALSE,
    fecha_pago        DATE,
    CONSTRAINT fk_plan_pre FOREIGN KEY (id_prestamo) REFERENCES prestamo(id_prestamo)
);

-- ---------------------------------------------------------------------
--  Firma con código OTP (relación polimórfica: doc_tipo + referencia_id, sin FK)
-- ---------------------------------------------------------------------
CREATE TABLE actualizacion_datos (
    id_actualizacion BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_empleado      BIGINT        NOT NULL,
    documento        VARCHAR(15)   NOT NULL,
    nombres          VARCHAR(60)   NOT NULL,
    apellidos        VARCHAR(60)   NOT NULL,
    celular          VARCHAR(15)   NOT NULL,
    correo           VARCHAR(80),
    direccion        VARCHAR(120),
    fecha_nacimiento DATE          NOT NULL,
    cargo_id         BIGINT        NOT NULL,
    salario          DECIMAL(12,2) NOT NULL,
    resumen_cambios  VARCHAR(1000) NOT NULL,
    estado           VARCHAR(20)   NOT NULL,    -- pendiente_firma / aplicada / cancelada
    creada_el        DATETIME(6)   NOT NULL,
    aplicada_el      DATETIME(6),
    CONSTRAINT fk_act_emp   FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado),
    CONSTRAINT fk_act_cargo FOREIGN KEY (cargo_id)    REFERENCES cargo(id_cargo)
);

CREATE TABLE firma (
    id_firma        BIGINT AUTO_INCREMENT PRIMARY KEY,
    doc_tipo        VARCHAR(20)  NOT NULL,      -- actualizacion_datos / prestamo
    referencia_id   BIGINT       NOT NULL,      -- id del préstamo o de la actualización
    firmante        VARCHAR(15)  NOT NULL,      -- empleado / gerente
    nombre_firmante VARCHAR(125) NOT NULL,
    celular         VARCHAR(15)  NOT NULL,
    codigo_otp      VARCHAR(6)   NOT NULL,      -- código enviado por WhatsApp
    enviado_el      DATETIME(6)  NOT NULL,      -- para el vencimiento (10 minutos)
    firmado_el      DATETIME(6),
    intentos        INT          NOT NULL DEFAULT 0,
    estado          VARCHAR(12)  NOT NULL,      -- pendiente / firmado / vencido
    INDEX idx_firma_documento (doc_tipo, referencia_id)
);

-- ---------------------------------------------------------------------
--  Nómina
-- ---------------------------------------------------------------------
CREATE TABLE descuento_nomina (
    id_descuento BIGINT AUTO_INCREMENT PRIMARY KEY,
    periodo      VARCHAR(7)    NOT NULL,        -- AAAA-MM
    id_empleado  BIGINT        NOT NULL,
    prestamo_id  BIGINT,                        -- OPCIONAL: el descuento del aporte no tiene préstamo
    numero_cuota INT,
    concepto     VARCHAR(10)   NOT NULL,        -- aporte / cuota
    valor        DECIMAL(12,2) NOT NULL,
    generado_el  DATETIME(6)   NOT NULL,
    CONSTRAINT uk_descuento UNIQUE (periodo, id_empleado, concepto, prestamo_id),
    INDEX idx_descuento_periodo (periodo),
    CONSTRAINT fk_des_emp FOREIGN KEY (id_empleado) REFERENCES empleado(id_empleado),
    CONSTRAINT fk_des_pre FOREIGN KEY (prestamo_id) REFERENCES prestamo(id_prestamo)
);

-- =====================================================================
--  DATOS DE PRUEBA (TAREA 2)
-- =====================================================================
INSERT INTO tipo_prestamo (id_tipo, nombre, monto_max, plazo_max, tasa) VALUES
 (1, 'Vehiculo',  80000000, 60, 1.20),
 (2, 'Libre',     20000000, 36, 1.80),
 (3, 'Educativo', 15000000, 48, 0.90),
 (4, 'Libranza',  10000000, 24, 1.50);

INSERT INTO cargo (id_cargo, nombre, salario) VALUES
 (1, 'Gerente del fondo',          9500000),
 (2, 'Desarrollador de software',  6200000),
 (3, 'Analista de datos',          5400000),
 (4, 'Ingeniero de soporte',       4100000),
 (5, 'Diseñador UX',               4800000),
 (6, 'Auxiliar administrativo',    2300000);

-- Daniela (cargo 'Gerente del fondo') firma los préstamos como gerente. Julián no está afiliado (RN-02).
INSERT INTO empleado (id_empleado, documento, nombres, apellidos, celular, correo, direccion, fecha_nacimiento, cargo_id, salario, activo) VALUES
 (1, '1052390111', 'Valentina', 'Ríos Gómez', '3101110001', 'valentina.rios@fem.com.co', 'Cra 10 # 15-20, Duitama', '1994-03-12', 2, 6200000, TRUE),
 (2, '1052390222', 'Camilo', 'Suárez Pinto', '3101110002', 'camilo.suarez@fem.com.co', 'Calle 8 # 4-31, Sogamoso', '1990-07-25', 3, 5400000, TRUE),
 (3, '1052390333', 'Laura', 'Medina Rojas', '3101110003', 'laura.medina@fem.com.co', 'Av. Las Américas # 22-10, Duitama', '1998-11-02', 6, 2300000, TRUE),
 (4, '1052390444', 'Daniela', 'Cárdenas Vargas', '3101110004', 'daniela.cardenas@fem.com.co', 'Calle 20 # 9-45, Tunja', '1985-05-18', 1, 9500000, TRUE),
 (5, '1052390555', 'Santiago', 'Pérez Niño', '3101110005', 'santiago.perez@fem.com.co', 'Cra 5 # 12-08, Paipa', '1996-01-30', 4, 4100000, TRUE),
 (6, '1052390666', 'Mariana', 'López Castro', '3101110006', 'mariana.lopez@fem.com.co', 'Calle 14 # 11-60, Tunja', '1993-09-09', 5, 4800000, TRUE),
 (7, '1052390777', 'Julián', 'Becerra Mora', '3101110007', NULL, NULL, '2000-04-14', 4, 3900000, TRUE);

-- Afiliación hace 6 meses con aporte del 5% del salario; el saldo es la suma de los aportes
INSERT INTO afiliacion (id_afiliacion, id_empleado, fecha_afiliacion, aporte_mensual, saldo_ahorro) VALUES
 (1, 1, '2026-06-01', 310000, 2010000),
 (2, 2, '2026-06-01', 270000, 1620000),
 (3, 3, '2026-06-01', 115000, 690000),
 (4, 4, '2026-06-01', 475000, 3250000),
 (5, 5, '2026-06-01', 205000, 1230000),
 (6, 6, '2026-06-01', 240000, 1440000);

INSERT INTO aportes (id_empleado, valor, fecha, tipo) VALUES
 (1, 310000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (1, 310000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (1, 310000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (1, 310000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (1, 310000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (1, 310000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (2, 270000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (3, 115000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (4, 475000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (5, 205000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-06-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-07-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-08-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-09-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-10-05', 'AHORRO_OBLIGATORIO'),
 (6, 240000, '2026-11-05', 'AHORRO_OBLIGATORIO'),
 (1, 150000, '2026-11-07', 'AHORRO_VOLUNTARIO'),
 (4, 400000, '2026-10-07', 'AHORRO_VOLUNTARIO');

-- Un préstamo por estado. La cuota sale de la fórmula de amortización (sistema francés).
INSERT INTO prestamo (id_prestamo, id_empleado, id_tipo, monto, plazo_meses, tasa, cuota_mensual, descuenta_nomina, estado, fecha_solicitud) VALUES
 (1, 1, 2, 1000000, 12, 1.80, 93402, TRUE, 'en_pago', '2026-09-07'),
 (2, 2, 4, 600000, 6, 1.50, 105315, TRUE, 'en_pago', '2026-10-07'),
 (3, 5, 1, 8000000, 48, 1.20, 220220, TRUE, 'aprobado', '2026-11-27'),
 (4, 6, 3, 2500000, 24, 0.90, 116288, TRUE, 'solicitado', '2026-12-07');

-- Plan de pagos: interés = saldo * i; abono = cuota - interés; saldo = saldo - abono
INSERT INTO plan_pago (id_prestamo, numero, fecha_vencimiento, valor, abono, interes, saldo, pagada, fecha_pago) VALUES
 (1, 1, '2026-10-07', 93402, 75402, 18000, 924598, TRUE, '2026-10-07'),
 (1, 2, '2026-11-07', 93402, 76759, 16643, 847839, TRUE, '2026-11-07'),
 (1, 3, '2026-12-07', 93402, 78141, 15261, 769698, FALSE, NULL),
 (1, 4, '2027-01-07', 93402, 79547, 13855, 690151, FALSE, NULL),
 (1, 5, '2027-02-07', 93402, 80979, 12423, 609172, FALSE, NULL),
 (1, 6, '2027-03-07', 93402, 82437, 10965, 526735, FALSE, NULL),
 (1, 7, '2027-04-07', 93402, 83921, 9481, 442814, FALSE, NULL),
 (1, 8, '2027-05-07', 93402, 85431, 7971, 357383, FALSE, NULL),
 (1, 9, '2027-06-07', 93402, 86969, 6433, 270414, FALSE, NULL),
 (1, 10, '2027-07-07', 93402, 88535, 4867, 181879, FALSE, NULL),
 (1, 11, '2027-08-07', 93402, 90128, 3274, 91751, FALSE, NULL),
 (1, 12, '2027-09-07', 93403, 91751, 1652, 0, FALSE, NULL),
 (2, 1, '2026-11-07', 105315, 96315, 9000, 503685, TRUE, '2026-11-07'),
 (2, 2, '2026-12-07', 105315, 97760, 7555, 405925, FALSE, NULL),
 (2, 3, '2027-01-07', 105315, 99226, 6089, 306699, FALSE, NULL),
 (2, 4, '2027-02-07', 105315, 100715, 4600, 205984, FALSE, NULL),
 (2, 5, '2027-03-07', 105315, 102225, 3090, 103759, FALSE, NULL),
 (2, 6, '2027-04-07', 105315, 103759, 1556, 0, FALSE, NULL),
 (3, 1, '2026-12-27', 220220, 124220, 96000, 7875780, FALSE, NULL),
 (3, 2, '2027-01-27', 220220, 125711, 94509, 7750069, FALSE, NULL),
 (3, 3, '2027-02-27', 220220, 127219, 93001, 7622850, FALSE, NULL),
 (3, 4, '2027-03-27', 220220, 128746, 91474, 7494104, FALSE, NULL),
 (3, 5, '2027-04-27', 220220, 130291, 89929, 7363813, FALSE, NULL),
 (3, 6, '2027-05-27', 220220, 131854, 88366, 7231959, FALSE, NULL),
 (3, 7, '2027-06-27', 220220, 133436, 86784, 7098523, FALSE, NULL),
 (3, 8, '2027-07-27', 220220, 135038, 85182, 6963485, FALSE, NULL),
 (3, 9, '2027-08-27', 220220, 136658, 83562, 6826827, FALSE, NULL),
 (3, 10, '2027-09-27', 220220, 138298, 81922, 6688529, FALSE, NULL),
 (3, 11, '2027-10-27', 220220, 139958, 80262, 6548571, FALSE, NULL),
 (3, 12, '2027-11-27', 220220, 141637, 78583, 6406934, FALSE, NULL),
 (3, 13, '2027-12-27', 220220, 143337, 76883, 6263597, FALSE, NULL),
 (3, 14, '2028-01-27', 220220, 145057, 75163, 6118540, FALSE, NULL),
 (3, 15, '2028-02-27', 220220, 146798, 73422, 5971742, FALSE, NULL),
 (3, 16, '2028-03-27', 220220, 148559, 71661, 5823183, FALSE, NULL),
 (3, 17, '2028-04-27', 220220, 150342, 69878, 5672841, FALSE, NULL),
 (3, 18, '2028-05-27', 220220, 152146, 68074, 5520695, FALSE, NULL),
 (3, 19, '2028-06-27', 220220, 153972, 66248, 5366723, FALSE, NULL),
 (3, 20, '2028-07-27', 220220, 155819, 64401, 5210904, FALSE, NULL),
 (3, 21, '2028-08-27', 220220, 157689, 62531, 5053215, FALSE, NULL),
 (3, 22, '2028-09-27', 220220, 159581, 60639, 4893634, FALSE, NULL),
 (3, 23, '2028-10-27', 220220, 161496, 58724, 4732138, FALSE, NULL),
 (3, 24, '2028-11-27', 220220, 163434, 56786, 4568704, FALSE, NULL),
 (3, 25, '2028-12-27', 220220, 165396, 54824, 4403308, FALSE, NULL),
 (3, 26, '2029-01-27', 220220, 167380, 52840, 4235928, FALSE, NULL),
 (3, 27, '2029-02-27', 220220, 169389, 50831, 4066539, FALSE, NULL),
 (3, 28, '2029-03-27', 220220, 171422, 48798, 3895117, FALSE, NULL),
 (3, 29, '2029-04-27', 220220, 173479, 46741, 3721638, FALSE, NULL),
 (3, 30, '2029-05-27', 220220, 175560, 44660, 3546078, FALSE, NULL),
 (3, 31, '2029-06-27', 220220, 177667, 42553, 3368411, FALSE, NULL),
 (3, 32, '2029-07-27', 220220, 179799, 40421, 3188612, FALSE, NULL),
 (3, 33, '2029-08-27', 220220, 181957, 38263, 3006655, FALSE, NULL),
 (3, 34, '2029-09-27', 220220, 184140, 36080, 2822515, FALSE, NULL),
 (3, 35, '2029-10-27', 220220, 186350, 33870, 2636165, FALSE, NULL),
 (3, 36, '2029-11-27', 220220, 188586, 31634, 2447579, FALSE, NULL),
 (3, 37, '2029-12-27', 220220, 190849, 29371, 2256730, FALSE, NULL),
 (3, 38, '2030-01-27', 220220, 193139, 27081, 2063591, FALSE, NULL),
 (3, 39, '2030-02-27', 220220, 195457, 24763, 1868134, FALSE, NULL),
 (3, 40, '2030-03-27', 220220, 197802, 22418, 1670332, FALSE, NULL),
 (3, 41, '2030-04-27', 220220, 200176, 20044, 1470156, FALSE, NULL),
 (3, 42, '2030-05-27', 220220, 202578, 17642, 1267578, FALSE, NULL),
 (3, 43, '2030-06-27', 220220, 205009, 15211, 1062569, FALSE, NULL),
 (3, 44, '2030-07-27', 220220, 207469, 12751, 855100, FALSE, NULL),
 (3, 45, '2030-08-27', 220220, 209959, 10261, 645141, FALSE, NULL),
 (3, 46, '2030-09-27', 220220, 212478, 7742, 432663, FALSE, NULL),
 (3, 47, '2030-10-27', 220220, 215028, 5192, 217635, FALSE, NULL),
 (3, 48, '2030-11-27', 220247, 217635, 2612, 0, FALSE, NULL),
 (4, 1, '2027-01-07', 116288, 93788, 22500, 2406212, FALSE, NULL),
 (4, 2, '2027-02-07', 116288, 94632, 21656, 2311580, FALSE, NULL),
 (4, 3, '2027-03-07', 116288, 95484, 20804, 2216096, FALSE, NULL),
 (4, 4, '2027-04-07', 116288, 96343, 19945, 2119753, FALSE, NULL),
 (4, 5, '2027-05-07', 116288, 97210, 19078, 2022543, FALSE, NULL),
 (4, 6, '2027-06-07', 116288, 98085, 18203, 1924458, FALSE, NULL),
 (4, 7, '2027-07-07', 116288, 98968, 17320, 1825490, FALSE, NULL),
 (4, 8, '2027-08-07', 116288, 99859, 16429, 1725631, FALSE, NULL),
 (4, 9, '2027-09-07', 116288, 100757, 15531, 1624874, FALSE, NULL),
 (4, 10, '2027-10-07', 116288, 101664, 14624, 1523210, FALSE, NULL),
 (4, 11, '2027-11-07', 116288, 102579, 13709, 1420631, FALSE, NULL),
 (4, 12, '2027-12-07', 116288, 103502, 12786, 1317129, FALSE, NULL),
 (4, 13, '2028-01-07', 116288, 104434, 11854, 1212695, FALSE, NULL),
 (4, 14, '2028-02-07', 116288, 105374, 10914, 1107321, FALSE, NULL),
 (4, 15, '2028-03-07', 116288, 106322, 9966, 1000999, FALSE, NULL),
 (4, 16, '2028-04-07', 116288, 107279, 9009, 893720, FALSE, NULL),
 (4, 17, '2028-05-07', 116288, 108245, 8043, 785475, FALSE, NULL),
 (4, 18, '2028-06-07', 116288, 109219, 7069, 676256, FALSE, NULL),
 (4, 19, '2028-07-07', 116288, 110202, 6086, 566054, FALSE, NULL),
 (4, 20, '2028-08-07', 116288, 111194, 5094, 454860, FALSE, NULL),
 (4, 21, '2028-09-07', 116288, 112194, 4094, 342666, FALSE, NULL),
 (4, 22, '2028-10-07', 116288, 113204, 3084, 229462, FALSE, NULL),
 (4, 23, '2028-11-07', 116288, 114223, 2065, 115239, FALSE, NULL),
 (4, 24, '2028-12-07', 116276, 115239, 1037, 0, FALSE, NULL);

-- RN-08: los préstamos aprobados / en pago ya tienen la firma del empleado y la de la gerente.
-- El préstamo 4 (solicitado) no tiene firmas: sirve para demostrar el flujo de doble firma.
INSERT INTO firma (doc_tipo, referencia_id, firmante, nombre_firmante, celular, codigo_otp, enviado_el, firmado_el, intentos, estado) VALUES
 ('prestamo', 1, 'empleado', 'Valentina Ríos Gómez', '3101110001', '482913', '2026-09-07 09:27:00', '2026-09-07 09:30:00', 0, 'firmado'),
 ('prestamo', 1, 'gerente', 'Daniela Cárdenas Vargas', '3101110004', '730158', '2026-09-07 11:27:00', '2026-09-07 11:30:00', 0, 'firmado'),
 ('prestamo', 2, 'empleado', 'Camilo Suárez Pinto', '3101110002', '265047', '2026-10-07 09:27:00', '2026-10-07 09:30:00', 0, 'firmado'),
 ('prestamo', 2, 'gerente', 'Daniela Cárdenas Vargas', '3101110004', '918362', '2026-10-07 11:27:00', '2026-10-07 11:30:00', 0, 'firmado'),
 ('prestamo', 3, 'empleado', 'Santiago Pérez Niño', '3101110005', '540721', '2026-11-27 09:27:00', '2026-11-27 09:30:00', 0, 'firmado'),
 ('prestamo', 3, 'gerente', 'Daniela Cárdenas Vargas', '3101110004', '103896', '2026-11-27 11:27:00', '2026-11-27 11:30:00', 0, 'firmado');

-- descuento_nomina y actualizacion_datos empiezan vacías: se llenan desde la aplicación.
