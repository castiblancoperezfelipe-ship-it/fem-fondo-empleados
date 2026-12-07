# FEM · Fondo de Empleados de Rubí Cosméticos

Taller SENA: **ORM con Hibernate en Java** (Jhon Cárdenas y Andrés Felipe).

Es una aplicación web para el fondo de empleados de una marca de maquillaje (ficticia). Sirve para:
- registrar **asociados** (empleadas/os de las tiendas),
- llevar sus **aportes** de ahorro (obligatorio y voluntario),
- solicitar, aprobar y pagar **créditos**, con su tabla de amortización por **cuotas**.

## Tecnologías
- Java 17+ · Spring Boot 3.3
- **Hibernate 6** (vía Spring Data JPA) como ORM
- Thymeleaf para las vistas
- MySQL (por defecto) o H2 en memoria

## Cómo correrlo en Visual Studio Code
1. Instalar **Extension Pack for Java** y **Spring Boot Extension Pack**.
2. Abrir la carpeta `fem-web` (Archivo → Abrir carpeta).
3. Esperar a que VS Code descargue las dependencias de Maven (la primera vez tarda unos minutos).
4. Abrir `src/main/java/com/rubi/fem/FemApplication.java` y darle **Run** (o usar el panel *Spring Boot Dashboard*).
   - Si tienen Maven instalado, también sirve: `mvn spring-boot:run`
5. Entrar a **http://localhost:8080**

Al arrancar por primera vez se cargan datos de ejemplo (6 asociados, aportes de 6 meses y 3 créditos).

## Base de datos: MySQL (por defecto)
1. Tener MySQL 8 corriendo en `localhost:3306`.
2. Escribir la clave del usuario `root` en `src/main/resources/application-mysql.properties` (línea `spring.datasource.password=`).
3. Ejecutar la app. La base `fem_rubi` se crea sola y Hibernate crea las tablas (`ddl-auto=update`): los datos **se conservan** entre reinicios.
4. Para ver las tablas: MySQL Workbench → esquema `fem_rubi`.

### Volver a H2 en memoria (sin instalar nada)
Ejecutar con el perfil h2: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`
(o en VS Code agregar `--spring.profiles.active=h2` en los argumentos).
Consola: http://localhost:8080/h2 (JDBC URL `jdbc:h2:mem:fem_rubi`, usuario `sa`, sin clave). Los datos se borran al reiniciar.

## Modelo (entidades de Hibernate)

```
Asociado 1 ──── N Aporte
Asociado 1 ──── N Credito 1 ──── N Cuota
```

| Clase | Tabla | Relaciones |
|---|---|---|
| `Asociado` | asociados | `@OneToMany` aportes y créditos (cascade + orphanRemoval) |
| `Aporte` | aportes | `@ManyToOne` asociado |
| `Credito` | creditos | `@ManyToOne` asociado · `@OneToMany` cuotas |
| `Cuota` | cuotas | `@ManyToOne` crédito |

## Qué mostrar de Hibernate en la exposición
| Concepto | Dónde está |
|---|---|
| Mapeo objeto-relacional (`@Entity`, `@Table`, `@Column`, `@Id`, `@GeneratedValue`) | `modelo/*.java` |
| Relaciones `@OneToMany` / `@ManyToOne` / `@JoinColumn` | `Asociado`, `Credito`, `Aporte`, `Cuota` |
| Enums guardados como texto (`@Enumerated(EnumType.STRING)`) | `Aporte.tipo`, `Credito.estado` |
| Hibernate crea las tablas solo (`ddl-auto`) | `application.properties` |
| SQL generado por Hibernate en consola (`show-sql`) | la terminal al usar la app |
| **Session nativa de Hibernate + HQL** (`SUM`, `GROUP BY`, parámetros, navegar relaciones `q.credito.asociado`) | `repositorio/ConsultasHibernate.java` |
| HQL con `@Query` y `JOIN FETCH` (evita el problema N+1) | `AsociadoRepositorio`, `AporteRepositorio` |
| Cascade: guardar un crédito guarda sus cuotas; borrar un asociado borra todo | `CreditoServicio.solicitar`, borrar asociado |
| *Dirty checking* (UPDATE sin llamar a `save`) | `CreditoServicio.cambiarEstado` |
| Carga perezosa (`FetchType.LAZY`) | relaciones `@ManyToOne` |
| Transacciones (`@Transactional`) | `CreditoServicio` |

## Reglas del negocio
- Cupo de crédito = **3 veces** lo ahorrado por el asociado, **menos** el capital que aún debe y los créditos que tiene por aprobar.
- Plazo de 1 a 36 meses.
- Tasas mensuales: Libre inversión 1,5% · Educación 0,9% · Kit de productos Rubí 0,5%.
- Cuota fija (sistema francés). Las cuotas se pagan en orden; al pagar la última, el crédito pasa a *Pagado*.
- Un asociado retirado no puede pedir créditos ni registrar aportes.
- Los aportes no pueden tener fecha futura. La cédula solo admite números (5 a 15 dígitos).
