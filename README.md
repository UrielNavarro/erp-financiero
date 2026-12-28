# ERP Financiero Modular

Aplicación web para el control de proveedores, compras y reportes de gasto de un negocio pequeño.

El proyecto nació durante una estadía profesional en una microempresa que necesitaba un ERP para su operación. Este repositorio contiene una versión adaptada como portafolio, sin identidad de la organización y con datos ficticios. Corresponde a la primera fase: compras y proveedores.

## Problema que resuelve

Llevar las cuentas por pagar en hojas de cálculo provoca problemas que este sistema atiende:

| Problema | Solución en el sistema |
|---|---|
| Dos personas editan el mismo archivo y una sobrescribe a la otra | Bloqueo optimista: el guardado sobre una versión desactualizada se rechaza |
| Datos capturados con formatos distintos o incongruentes | Catálogos cerrados y reglas de fechas, IVA y pago validadas en el servidor |
| Comprobantes XML y PDF dispersos en correos y carpetas | Archivos adjuntos a cada compra |
| No se sabe quién registró o modificó un dato | Autor y fecha de creación y de última modificación |
| Reportes mensuales armados a mano | Reportes calculados a partir de las compras registradas |

## Funcionalidades

- **Acceso:** inicio y cierre de sesión con contraseñas cifradas con BCrypt.
- **Proveedores:** alta, consulta, edición, baja lógica y búsqueda por nombre, razón social o RFC.
- **Compras:** registro con cálculo de IVA y total, métodos PUE y PPD, estatus de pago, días corrientes y vencimiento, filtros combinables, y adjuntos XML y PDF.
- **Reportes:** resumen mensual y matriz de gasto por proveedor y mes, por año fiscal.

## Stack

| Capa | Tecnologías |
|---|---|
| Backend | Java 21, Spring Boot 4.0.7, Spring Security, Spring Data JPA (Hibernate), Bean Validation, Lombok |
| Base de datos | MySQL 8 |
| Frontend | HTML5, CSS3, JavaScript sin framework, Bootstrap 5.3, Tom Select, SweetAlert2 |
| Construcción | Maven |

## Arquitectura

El frontend son archivos estáticos servidos por la misma aplicación Spring Boot y consume una API REST con `fetch`. La autenticación usa una sesión de servidor.

```mermaid
flowchart LR
    N[Navegador<br/>HTML + JavaScript] -->|JSON / multipart| C[Controladores REST]
    C --> S[Servicios<br/>reglas de negocio]
    S --> R[Repositorios JPA]
    R --> DB[(MySQL)]
    S --> F[(Sistema de archivos<br/>XML / PDF)]
```

```
src/main/java/com/erpfinanciero/
├── config/         Seguridad y zona horaria
├── controllers/    Endpoints REST
├── dtos/           Contratos de entrada y salida
├── exceptions/     Manejo uniforme de errores
├── model/          Entidades, objetos incrustados y enumeraciones
├── repositories/   Consultas JPA
├── services/       Reglas de negocio y manejo de archivos
└── util/           Concurrencia y paginación

src/main/resources/static/    Vistas, scripts y estilos
database/seed.sql             Datos de demostración
```

### Decisiones de diseño

- El servidor recalcula IVA y total con `BigDecimal`; no confía en los importes del cliente.
- El listado, los filtros y la paginación se resuelven en la base de datos.
- Las bajas son lógicas, para conservar el historial.
- La "fecha de hoy" depende de una zona horaria de negocio configurable (`app.zona-horaria`), no de la del servidor.

### Manejo de archivos XML y PDF

- Se envían junto con los datos de la compra en una petición `multipart/form-data` (máximo 5 MB por archivo).
- Se guardan en disco con un nombre UUID, en las subcarpetas `xml/` y `pdf/`. La base de datos solo conserva la ruta.
- Un archivo reemplazado o eliminado se borra después de confirmar el cambio en la base de datos.
- El contenido del XML no se procesa: es un comprobante adjunto.

## Ejecución local

### Requisitos

- JDK 21
- MySQL 8
- Maven 3.9 o posterior (o un IDE con Maven integrado, como IntelliJ IDEA)
- Conexión a internet: las librerías del frontend se cargan desde CDN

### 1. Clonar el repositorio

```bash
git clone https://github.com/UrielNavarro/erp-financiero.git
cd erp-financiero
```

### 2. Crear la base de datos

```sql
CREATE DATABASE erp_financiero CHARACTER SET utf8mb4;
```

### 3. Configurar las variables de entorno

| Variable | Descripción | Valor por defecto |
|---|---|---|
| `DB_URL` | URL JDBC | `jdbc:mysql://localhost:3306/erp_financiero?useSSL=false&serverTimezone=UTC` |
| `DB_USERNAME` | Usuario de MySQL | `root` |
| `DB_PASSWORD` | Contraseña de MySQL | `cambiar_password` (marcador; debe sustituirse) |
| `APP_FILES_PATH` | Carpeta de los comprobantes | `./facturas` |

PowerShell:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "tu_contraseña"
```

Bash:

```bash
export DB_USERNAME=root
export DB_PASSWORD='tu_contraseña'
```

En IntelliJ IDEA se definen en **Run → Edit Configurations → Environment variables**.

Si MySQL responde `Public Key Retrieval is not allowed`, define `DB_URL` con el valor por defecto más `&allowPublicKeyRetrieval=true` (solo en local).

### 4. Arrancar la aplicación

```bash
mvn spring-boot:run
```

En el primer arranque, Hibernate crea las tablas.

### 5. Cargar los datos de demostración

Con las tablas ya creadas, desde la raíz del proyecto y en otra terminal:

```bash
mysql -u root -p --default-character-set=utf8mb4 -e "source database/seed.sql"
```

También puede abrirse `database/seed.sql` en MySQL Workbench y ejecutarse completo.

### 6. Ingresar

Abrir <http://localhost:8080>.

| Correo | Contraseña |
|---|---|
| `demo@example.com` | `Demo1234!` |

Estas credenciales son ficticias y solo para un entorno local.

## Capturas

### Inicio de sesión

![Pantalla de inicio de sesión](docs/screenshots/01-login.png)

### Catálogo de compras

![Listado de compras con filtros, estatus y vencimientos](docs/screenshots/02-compras.png)

### Detalle de una compra

![Detalle de una compra con importes, plazos y comprobantes](docs/screenshots/03-detalle-compra.png)

### Catálogo de proveedores

![Listado de proveedores con buscador](docs/screenshots/04-proveedores.png)

### Reporte mensual

![Reporte mensual de compras](docs/screenshots/05-reporte-mensual.png)

## Limitaciones conocidas

Es un proyecto de portafolio pensado para ejecutarse en local. **No está desplegado en producción** ni preparado para exponerse a internet.

- La protección CSRF está deshabilitada.
- El identificador de sesión no se renueva al iniciar sesión.
- No hay roles ni pantalla de administración de usuarios.
- Los adjuntos se validan por extensión, no por contenido.
- El esquema se genera con `ddl-auto=update`; no hay migraciones versionadas.
- No incluye una suite de pruebas automatizadas de las reglas de negocio; la validación fue mediante pruebas funcionales manuales.
