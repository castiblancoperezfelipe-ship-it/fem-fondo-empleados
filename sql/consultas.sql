-- =====================================================================
--  FEM · Consultas de la sección 6.2 del taller y reportes (MySQL 8)
--  En la aplicación están escritas en HQL con parámetros en
--  src/main/java/com/rubi/fem/repositorio/ConsultasHibernate.java
--  y se ven en las páginas /reportes y /nomina.
--  Aquí los parámetros se declaran con SET @variable (nunca se concatena texto).
-- =====================================================================
USE fem;

-- ---------------------------------------------------------------------
-- 6.2 (1) Empleados con el total de sus cuotas mensuales y el porcentaje
--         que representan de su salario (préstamos aprobados o en pago).
-- ---------------------------------------------------------------------
SELECT e.id_empleado,
       CONCAT(e.nombres, ' ', e.apellidos)                          AS empleado,
       e.salario,
       COALESCE(SUM(p.cuota_mensual), 0)                            AS total_cuotas,
       ROUND(COALESCE(SUM(p.cuota_mensual), 0) * 100 / e.salario, 1) AS porcentaje_salario
FROM empleado e
LEFT JOIN prestamo p
       ON p.id_empleado = e.id_empleado
      AND p.estado IN ('aprobado', 'en_pago')
WHERE e.activo = TRUE
GROUP BY e.id_empleado, e.nombres, e.apellidos, e.salario
ORDER BY total_cuotas DESC, e.apellidos;

-- Variante con la regla RN-05 completa: aporte + cuotas (incluye solicitados) frente al 50 % del salario
SELECT CONCAT(e.nombres, ' ', e.apellidos)                       AS empleado,
       e.salario * 0.50                                          AS limite_50,
       COALESCE(a.aporte_mensual, 0)                             AS aporte,
       COALESCE(SUM(p.cuota_mensual), 0)                         AS cuotas,
       e.salario * 0.50 - COALESCE(a.aporte_mensual, 0)
                        - COALESCE(SUM(p.cuota_mensual), 0)      AS disponible
FROM empleado e
LEFT JOIN afiliacion a ON a.id_empleado = e.id_empleado
LEFT JOIN prestamo p   ON p.id_empleado = e.id_empleado AND p.estado IN ('solicitado', 'aprobado', 'en_pago')
WHERE e.activo = TRUE
GROUP BY e.id_empleado, e.nombres, e.apellidos, e.salario, a.aporte_mensual;

-- ---------------------------------------------------------------------
-- 6.2 (2) / RF-22  Total de descuentos por nómina de un período, por empleado
-- ---------------------------------------------------------------------
SET @periodo = '2026-12';

SELECT e.id_empleado,
       CONCAT(e.nombres, ' ', e.apellidos)                          AS empleado,
       SUM(CASE WHEN d.concepto = 'aporte' THEN d.valor ELSE 0 END) AS aporte_fondo,
       SUM(CASE WHEN d.concepto = 'cuota'  THEN d.valor ELSE 0 END) AS cuotas_prestamos,
       SUM(d.valor)                                                 AS total_descontado
FROM descuento_nomina d
JOIN empleado e ON e.id_empleado = d.id_empleado
WHERE d.periodo = @periodo
GROUP BY e.id_empleado, e.nombres, e.apellidos
ORDER BY e.apellidos;

-- Total recaudado en el período
SELECT d.periodo, COUNT(*) AS descuentos, SUM(d.valor) AS total_recaudado
FROM descuento_nomina d
WHERE d.periodo = @periodo
GROUP BY d.periodo;

-- ---------------------------------------------------------------------
-- 6.2 (3a) Préstamos aprobados CON LAS DOS FIRMAS (empleado y gerente)
-- ---------------------------------------------------------------------
SELECT p.id_prestamo, CONCAT(e.nombres, ' ', e.apellidos) AS empleado, t.nombre AS tipo,
       p.monto, p.estado,
       fe.firmado_el AS firma_empleado, fg.nombre_firmante AS gerente, fg.firmado_el AS firma_gerente
FROM prestamo p
JOIN empleado e      ON e.id_empleado = p.id_empleado
JOIN tipo_prestamo t ON t.id_tipo = p.id_tipo
JOIN firma fe ON fe.doc_tipo = 'prestamo' AND fe.referencia_id = p.id_prestamo
             AND fe.firmante = 'empleado' AND fe.estado = 'firmado'
JOIN firma fg ON fg.doc_tipo = 'prestamo' AND fg.referencia_id = p.id_prestamo
             AND fg.firmante = 'gerente'  AND fg.estado = 'firmado'
WHERE p.estado IN ('aprobado', 'en_pago', 'pagado')
ORDER BY p.id_prestamo;

-- 6.2 (3b) Préstamos PENDIENTES DE FIRMA y qué firma les falta
SELECT p.id_prestamo, CONCAT(e.nombres, ' ', e.apellidos) AS empleado, t.nombre AS tipo, p.monto,
       CASE WHEN EXISTS (SELECT 1 FROM firma f
                         WHERE f.doc_tipo = 'prestamo' AND f.referencia_id = p.id_prestamo
                           AND f.firmante = 'empleado' AND f.estado = 'firmado')
            THEN 'Falta la firma del gerente'
            ELSE 'Falta la firma del empleado' END AS falta
FROM prestamo p
JOIN empleado e      ON e.id_empleado = p.id_empleado
JOIN tipo_prestamo t ON t.id_tipo = p.id_tipo
WHERE p.estado = 'solicitado'
ORDER BY p.id_prestamo;

-- ---------------------------------------------------------------------
-- 6.2 (4) Total recaudado por tipo de préstamo (cuotas pagadas por nómina o directo)
-- ---------------------------------------------------------------------
SELECT t.nombre AS tipo, COUNT(*) AS cuotas_pagadas,
       SUM(pp.valor) AS total_recaudado, SUM(pp.interes) AS intereses, SUM(pp.abono) AS capital
FROM plan_pago pp
JOIN prestamo p      ON p.id_prestamo = pp.id_prestamo
JOIN tipo_prestamo t ON t.id_tipo = p.id_tipo
WHERE pp.pagada = TRUE
GROUP BY t.nombre
ORDER BY total_recaudado DESC;

-- ---------------------------------------------------------------------
-- RF-23  Préstamos por tipo y estado
-- ---------------------------------------------------------------------
SELECT t.nombre AS tipo,
       SUM(p.estado = 'solicitado') AS solicitados,
       SUM(p.estado = 'aprobado')   AS aprobados,
       SUM(p.estado = 'en_pago')    AS en_pago,
       SUM(p.estado = 'pagado')     AS pagados,
       SUM(p.estado = 'rechazado')  AS rechazados,
       COUNT(p.id_prestamo)         AS total,
       COALESCE(SUM(p.monto), 0)    AS monto_total
FROM tipo_prestamo t
LEFT JOIN prestamo p ON p.id_tipo = t.id_tipo
GROUP BY t.nombre
ORDER BY t.nombre;

-- ---------------------------------------------------------------------
-- Extra: historial de firmas de un documento (evidencia del flujo OTP)
-- ---------------------------------------------------------------------
SET @prestamo = 4;
SELECT id_firma, firmante, nombre_firmante, codigo_otp, enviado_el, firmado_el, intentos, estado
FROM firma
WHERE doc_tipo = 'prestamo' AND referencia_id = @prestamo
ORDER BY enviado_el, id_firma;
