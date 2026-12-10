# FEM · Fondo de Empleados

Taller SENA · Tecnólogo en Análisis y Desarrollo de Software (ADSO) · Jhon Cárdenas y Andrés Felipe.

Aplicación web para administrar un fondo de empleados:

- **Empleados y cargos**: registro, búsqueda por documento o apellido, borrado lógico.
- **Fondo**: afiliación, aporte mensual, aportes de ahorro y saldo.
- **Préstamos**: tipos de préstamo parametrizados, cuota con amortización francesa, plan de pagos y control de la capacidad de endeudamiento (50 % del salario).
- **Firma con código por WhatsApp (OTP)**: la actualización de datos del empleado y el préstamo solo valen cuando se firman con un código de 6 dígitos que vence a los 10 minutos. El préstamo necesita **dos firmas**: la del empleado y la de la gerente.
- **PDF** del préstamo firmado.
- **Nómina y reportes**: descuentos por período (aporte + cuotas), reportes por empleado, por tipo y por estado.

## Tecnologías

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 17 |
| Framework | Spring Boot 3.3 (Spring MVC) |
| Persistencia | Hibernate 6 con Spring Data JPA; HQL con parámetros |
| Base de datos | MySQL 8 (por defecto) o H2 en memoria (para pruebas rápidas) |
| Vistas | Thymeleaf + CSS propio |
| PDF | OpenPDF (derivado libre de iText) |
| WhatsApp | Simulado (log y bandeja en pantalla) o real con Twilio o CallMeBot |

## Requisitos

- JDK 17 o superior.
- Maven 3.9+ (o Visual Studio Code con *Extension Pack for Java*, que trae Maven).
- MySQL 8 en `localhost:3306`.

## Instalación

### 1. Crear la base de datos

```powershell
mysql -u root -p < sql/fem.sql
```

El script crea la base `fem`, todas las tablas con sus llaves foráneas y los datos de prueba: 4 tipos de préstamo, 6 cargos, 7 empleados (6 afiliados), aportes y un préstamo en cada estado.

Si no se carga el script, la aplicación crea las tablas sola (`ddl-auto=update`) y siembra los mismos datos la primera vez.

### 2. Configurar las credenciales (no van en el código)

Copiar `secretos.properties.ejemplo` como `secretos.properties`, en la raíz del proyecto, y llenar los valores:

```properties
DB_USER=root
DB_PASSWORD=su_clave
WHATSAPP_MODO=simulado
TWILIO_ACCOUNT_SID=
TWILIO_AUTH_TOKEN=
TWILIO_FROM=whatsapp:+14155238886
CALLMEBOT_APIKEY=
```

`secretos.properties` está en `.gitignore`: la clave de la base de datos y la de WhatsApp **nunca** se suben al repositorio. También se pueden pasar como variables de entorno con los mismos nombres.

### 3. Ejecutar

- **VS Code**: abrir la carpeta, esperar a que descargue las dependencias y darle *Run* a `src/main/java/com/rubi/fem/FemApplication.java`.
- **Consola**:

  ```powershell
  mvn spring-boot:run
  ```

Abrir **http://localhost:8080**.

Para probar sin MySQL (datos en memoria, se borran al cerrar):

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

### 4. WhatsApp real (opcional)

Por defecto el envío es **simulado**: el mensaje con el código se escribe en el log y en la página **Bandeja de WhatsApp** (`/whatsapp`, enlace en el pie de página). El taller lo permite: lo que se evalúa es el flujo del código.

#### Con Twilio (sandbox de WhatsApp)

1. Crear una cuenta gratuita en **twilio.com** (trae crédito de prueba).
2. En la consola ir a **Messaging → Try it out → Send a WhatsApp message**. Ahí aparece el número del sandbox (por ejemplo `+1 415 523 8886`) y un código del tipo `join palabra-palabra`.
3. Desde su WhatsApp enviar ese `join palabra-palabra` al número del sandbox. Solo los celulares que hagan este paso reciben mensajes.
4. Copiar el **Account SID** y el **Auth Token** de la página principal de la consola.
5. En `secretos.properties`:

   ```properties
   WHATSAPP_MODO=twilio
   TWILIO_ACCOUNT_SID=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
   TWILIO_AUTH_TOKEN=su_auth_token
   TWILIO_FROM=whatsapp:+14155238886
   ```

6. Poner su número (10 dígitos, sin el 57) como celular de un empleado de prueba y reiniciar la app.

El sandbox solo entrega mensajes libres durante 24 horas después del último mensaje que usted le envió. Si deja de llegar, vuelva a escribirle al número del sandbox. Si el envío falla, la bandeja `/whatsapp` muestra el motivo y el código queda en el log, así que el flujo de firma se puede completar igual.

#### Con CallMeBot

1. Desde su WhatsApp, enviar al bot de CallMeBot el mensaje `I allow callmebot to send me messages` y anotar la *apikey* que responde. Solo envía al celular que pidió la apikey.
2. Cambiar el celular de un empleado de prueba por el suyo.
3. En `secretos.properties` poner `WHATSAPP_MODO=callmebot` y `CALLMEBOT_APIKEY=su_apikey`.

## Módulos

| | |
|---|---|
| ![Inicio](docs/capturas/01-inicio.png) | ![Empleados](docs/capturas/02-empleados.png) |
| **Inicio**: indicadores del fondo | **Empleados**: búsqueda, alta, edición y borrado lógico |
| ![Aportes](docs/capturas/03-aportes.png) | ![Solicitar préstamo](docs/capturas/04-solicitar-prestamo.png) |
| **Aportes** de los afiliados | **Solicitud de préstamo** con simulador de cuota y capacidad |
| ![Préstamo solicitado](docs/capturas/05-prestamo-solicitado.png) | ![Préstamos](docs/capturas/17-prestamos.png) |
| **Préstamo solicitado**: plan de pagos y firmas | **Préstamos** por estado |
| ![Nómina](docs/capturas/15-nomina-periodo.png) | ![Reportes](docs/capturas/16-reportes.png) |
| **Nómina**: descuentos del período por empleado | **Reportes** y consultas de la sección 6.2 |

## Flujo de firma con código (OTP)

1. **Préstamo**: en el detalle se pulsa *Generar documento y enviar código al empleado*.
2. El sistema genera un código aleatorio de 6 dígitos (`SecureRandom`), lo guarda en la tabla `firma` con la hora de envío y lo envía por WhatsApp.
3. El empleado ingresa el código. Si es correcto y vigente, la firma queda registrada con fecha y hora. Automáticamente se envía otro código a la gerente.
4. Cuando la gerente firma, el préstamo pasa a **APROBADO**. Ya se puede descargar el PDF firmado.
5. **Actualización de datos**: al editar un empleado, los cambios quedan *pendientes de firma*. El código va al celular que el empleado tiene registrado, y los datos solo cambian cuando lo ingresa.

Reglas del código: vence a los 10 minutos, sirve una sola vez y, tras 3 intentos fallidos, se envía uno nuevo y el anterior queda vencido.

| | |
|---|---|
| ![Firma del empleado](docs/capturas/06-firma-empleado-pendiente.png) | ![Firma de la gerente](docs/capturas/07-firma-gerente-pendiente.png) |
| Código enviado al empleado | Luego, código enviado a la gerente |
| ![Préstamo aprobado](docs/capturas/08-prestamo-aprobado-dos-firmas.png) | ![Documento](docs/capturas/09-documento-prestamo.png) |
| Préstamo aprobado con las dos firmas | Documento del préstamo (pagaré + plan de pagos) |
| ![Actualización pendiente](docs/capturas/11-actualizacion-pendiente-de-firma.png) | ![Código reenviado](docs/capturas/18-codigo-reenviado-tras-3-intentos.png) |
| Actualización de datos pendiente de firma | Código nuevo tras 3 intentos fallidos |
| ![Historial](docs/capturas/12-empleado-con-cambio-pendiente.png) | ![Bandeja de WhatsApp](docs/capturas/13-bandeja-whatsapp.png) |
| Historial de actualizaciones del empleado | Bandeja de WhatsApp (envío simulado) |

### Evidencias

- [`docs/evidencias/otp-log.txt`](docs/evidencias/otp-log.txt): log de los envíos por WhatsApp (simulado), incluido el reenvío tras 3 intentos fallidos.
- [`docs/evidencias/firmas-bd.txt`](docs/evidencias/firmas-bd.txt): tabla `firma` en MySQL con códigos, horas de envío y de firma, intentos y estados, más los préstamos, las actualizaciones y los descuentos de nómina.
- [`docs/evidencias/prestamo-4-firmado.pdf`](docs/evidencias/prestamo-4-firmado.pdf): documento del préstamo firmado por el empleado y la gerente.

## Identidad de marca

FEM es un escenario de práctica: la marca es original y no usa colores, logos ni nombres de empresas reales. Los archivos están en [`docs/marca/`](docs/marca/).

**Logo.** La «F» sólida sobre Índigo con una moneda carmesí en la esquina: el fondo que guarda el ahorro.

| Isotipo | Isotipo claro | Logo horizontal | Logo en negativo |
|---|---|---|---|
| ![Isotipo](docs/marca/isotipo.svg) | ![Isotipo claro](docs/marca/isotipo-claro.svg) | ![Logo horizontal](docs/marca/logo-horizontal.svg) | ![Logo negativo](docs/marca/logo-horizontal-negativo.svg) |

El isotipo también es el favicon (`static/img/isotipo.svg`).

**Paleta** (proporción 60/30/10: neutros / índigo / carmesí). Estética futurista: encabezado oscuro con filete de luz, retícula y halos en el hero, botones con degradado y brillo.

| Rol | Color | Uso |
|---|---|---|
| Índigo 700 | `#2B2675` | Principal: botones, enlaces, avatares |
| Índigo 900 / 950 | `#17134F` / `#0F0C33` | Fondos de marca: encabezado, hero, pie, simulador |
| Carmesí 700 | `#7C0116` | Acento: texto de acento sobre fondo claro |
| Carmesí 500 / 400 | `#E0294F` / `#FF6B87` | Brillos, barritas, moneda y texto sobre fondos oscuros |
| Fondo / texto | `#F6F6FB` / `#14122B` | Neutros teñidos de índigo |
| Estados | ok `#17663F`, aviso `#835A06`, error `#B42318`, info `#1D5C8F` | Cada uno con su fondo pastel; todos cumplen contraste AA |

Los tokens (`--indigo-*`, `--carmesi-*`, `--e-1`…`--e-8`, radios 8/10/16 y sombras con tinte verde) están en la sección 1 de `estilos.css`.

**Tipografía.** *Sea-Dog* (Iconian Fonts, gratuita para uso no comercial) es la voz de marca y se usa **solo en el logotipo y en los títulos de página**; **Plus Jakarta Sans** (400–800) para toda la interfaz, los textos de lectura y las cifras de dinero; JetBrains Mono solo para el código OTP. Las fuentes están en `static/fonts/` (no dependen de Google). La palabra clave del titular del hero va en carmesí neón. El motivo gráfico son las ondas concéntricas de una moneda cayendo al fondo.

**Botones.** `.btn` (principal), `.btn-secundario`, `.btn-peligro`, `.btn-chico` y `.btn-bloque`; 44 px de alto, radio 10. Foco con contorno índigo y anillo carmesí, `:active` baja 1 px y `:disabled` al 50 %. Con `aria-busy="true"` el texto se oculta y aparece un spinner.

![Botón cargando](docs/marca/capturas/boton-cargando-1280.png)

**Pantallas de carga** (`static/js/fem.js`, sin librerías):

- *Barra superior* (`#carga-barra`) al navegar por enlaces internos, tras 120 ms.
- *Overlay de envío* (`#pantalla-carga`) al enviar un formulario POST, con el texto de `data-cargando` y `data-cargando-detalle`; el botón queda ocupado y se evita el doble envío.
- *Splash* solo en la primera visita de la sesión.
- Al volver con «atrás» se limpian spinners y overlays. Se respeta `prefers-reduced-motion`.

| Splash (móvil) | Overlay de envío |
|---|---|
| ![Splash](docs/marca/capturas/splash-390.png) | ![Overlay](docs/marca/capturas/carga-1280.png) |

**Capturas a 1280 px y 390 px.**

| Inicio | Empleados (hover) |
|---|---|
| ![Inicio](docs/marca/capturas/inicio-1280.png) | ![Empleados](docs/marca/capturas/empleados-hover-1280.png) |
| ![Inicio móvil](docs/marca/capturas/inicio-390.png) | ![Empleados móvil](docs/marca/capturas/empleados-390.png) |

| Solicitar préstamo | Firmar con código |
|---|---|
| ![Solicitar préstamo](docs/marca/capturas/prestamo-nuevo-1280.png) | ![Firmar](docs/marca/capturas/firmar-1280.png) |
| ![Solicitar préstamo móvil](docs/marca/capturas/prestamo-nuevo-390.png) | ![Firmar móvil](docs/marca/capturas/firmar-390.png) |

El PDF del préstamo firmado usa la misma paleta: encabezados en Índigo, fondo `#F3F2FC` y una línea carmesí bajo el título.

**Mejoras de experiencia.** Línea de progreso del préstamo con «siguiente paso»; código OTP en seis casillas con cuenta regresiva; solicitud con deslizadores, monto formateado y barra de capacidad de pago; modal de confirmación accesible; tareas pendientes en el inicio; tablas que se apilan en móvil; lista de empleados con búsqueda en vivo, filtros y vista de tabla; avisos temporales; migas de pan y barra de navegación inferior en móvil; aviso de modo de prueba; fechas relativas; tema claro y oscuro (botón en el encabezado).

## Modelo de datos

![Modelo entidad-relación](docs/modelo-er.png)

Versión vectorial: [`docs/modelo-er.svg`](docs/modelo-er.svg).

- `sql/fem.sql`: estructura completa y datos de prueba.
- `sql/consultas.sql`: consultas de la sección 6.2 y reportes.

La tabla `firma` tiene una relación **polimórfica**: `doc_tipo` + `referencia_id` apunta a un préstamo o a una actualización de datos, por eso no lleva llave foránea. En `descuento_nomina`, `prestamo_id` es opcional: el descuento del aporte no apunta a ningún préstamo.

## Arquitectura por capas

```
src/main/java/com/rubi/fem
├── modelo/        Entidades JPA (tablas) y enums
├── repositorio/   Acceso a datos: Spring Data JPA + ConsultasHibernate (Session y HQL a mano)
├── servicio/      Reglas de negocio (RN-01 a RN-11) y transacciones
├── controlador/   Presentación: rutas web y mensajes al usuario
└── config/        Datos de prueba
```

Los controladores no tienen reglas: si un dato llega por otra vía, el servicio igual lo rechaza. Todas las consultas usan parámetros (`:nombre`); nunca se concatena texto para armar SQL o HQL.

## Dónde está cada regla de negocio

| Regla | Dónde |
|---|---|
| RN-01 Documento y celular únicos | `EmpleadoServicio.validarUnicos` (también al aplicar una actualización firmada) |
| RN-02 Solo un empleado activo y afiliado pide préstamo | `PrestamoServicio.validarActivoYAfiliado` (al solicitar y antes de cada firma) |
| RN-03 Cuota fija por amortización | `PrestamoServicio.calcularCuota` y `generarCuotas` |
| RN-04 Monto y plazo dentro del tipo de préstamo | `PrestamoServicio.solicitar` |
| RN-05 Aporte + cuotas ≤ 50 % del salario | `PrestamoServicio.validarCapacidad` (al solicitar y antes de cada firma) |
| RN-06 Código aleatorio, de un solo uso, vence a los 10 min | `FirmaServicio.nuevoCodigo` y `FirmaServicio.verificar` |
| RN-07 La actualización de datos solo se aplica al firmar | `ActualizacionServicio` + `FlujoFirmaServicio.firmar` |
| RN-08 Préstamo APROBADO solo con las dos firmas | `FlujoFirmaServicio.firmar` → `PrestamoServicio.aprobarConFirmas` (no existe botón de aprobar) |
| RN-09 Solo se descuentan préstamos aprobados con las dos firmas | `NominaServicio.generar` |
| RN-10 No se eliminan préstamos, firmas ni descuentos | No hay operaciones de borrado: se cambia el estado (rechazado, vencido, cancelada) |
| RN-11 Código incorrecto o vencido no firma; 3 fallos → código nuevo | `FirmaServicio.verificar` (lanza `CodigoReenviadoException`) |

Detalle de transacciones: `FlujoFirmaServicio.firmar` usa `@Transactional(noRollbackFor = ReglaNegocioException.class)`. Así, aunque se muestre "Código incorrecto", el intento fallido queda guardado y no se pueden probar códigos sin límite.

## Consultas de la sección 6.2

| Consulta | En la app | SQL |
|---|---|---|
| Empleados con total de cuotas y % del salario | `/reportes` · `ConsultasHibernate.cuotasVsSalario` | `sql/consultas.sql` |
| Total de descuentos de un período por empleado | `/nomina` · `ConsultasHibernate.descuentosPorEmpleado` | `sql/consultas.sql` |
| Préstamos aprobados con dos firmas y pendientes de firma | `/reportes` · `prestamosConDosFirmas`, `prestamosPendientesDeFirma` | `sql/consultas.sql` |
| Total recaudado por tipo de préstamo | `/reportes` · `ConsultasHibernate.recaudadoPorTipo` | `sql/consultas.sql` |

## Datos de prueba

| Empleado | Cargo | Para probar |
|---|---|---|
| Daniela Cárdenas | Gerente del fondo | Firma los préstamos como gerente |
| Mariana López | Diseñador UX | Préstamo #4 *solicitado*, listo para la doble firma |
| Santiago Pérez | Ingeniero de soporte | Préstamo #3 *aprobado* (vehículo) |
| Valentina Ríos, Camilo Suárez | — | Préstamos *en pago* |
| Julián Becerra | Ingeniero de soporte | No está afiliado: no puede pedir préstamos (RN-02) |

Celulares de prueba: 3101110001 a 3101110007. Con el envío simulado, el código aparece en `/whatsapp` y en el log.
