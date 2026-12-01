# FinTechPro

FinTechPro es un proyecto académico de banca digital desarrollado para DAW II en CIBERTEC. Su objetivo es demostrar la coordinación entre microservicios, la autorización por roles y la trazabilidad de operaciones financieras simuladas. Está diseñado para demostraciones locales y portafolio.

## 📸 Vista previa del sistema

Las siguientes capturas muestran las principales funcionalidades de FinTechPro en un entorno de demostración con datos ficticios.

### Dashboard administrativo

Panel centralizado con indicadores de usuarios, cuentas bancarias, transacciones y préstamos.

![Dashboard administrativo](docs/screenshots/dashboard.webp)

### Control antifraude

Detección de patrones de riesgo, clasificación de alertas y gestión administrativa de operaciones sospechosas.

![Alertas de seguridad](docs/screenshots/alertas.webp)

### Auditoría y trazabilidad

Consulta de eventos registrados, identificación de usuarios ejecutores y seguimiento de operaciones sensibles.

![Auditoría administrativa](docs/screenshots/auditoria.webp)

### Asistente inteligente con Ollama

Asistente integrado de inteligencia artificial local para orientación y consultas autorizadas, sin necesidad de utilizar servicios externos de IA.

![Asistente inteligente](docs/screenshots/asistente-ia.webp)

### Gestión de cuentas bancarias

Administración de cuentas, consulta de saldos, estados y operaciones autorizadas.

![Gestión de cuentas](docs/screenshots/cuentas.webp)

### Gestión de transacciones

Consulta de movimientos financieros, depósitos, retiros, pagos y operaciones vinculadas.

![Gestión de transacciones](docs/screenshots/transacciones.webp)

### Gestión de préstamos

Administración de solicitudes, desembolsos, cronogramas, cuotas y estados de préstamos.

![Gestión de préstamos](docs/screenshots/prestamos.webp)

## Arquitectura y tecnologías

La interfaz usa Angular 21.2.26, Angular Material 21.2.14 y TypeScript 5.9.3.
Los cinco microservicios usan Java 17, Spring Boot 3.2.5 y MySQL 8.0 con
migraciones Flyway. Transacciones y préstamos usan Spring Cloud 2023.0.1
con OpenFeign. Docker Compose coordina el entorno local.

| Módulo | Tecnología | Puerto interno | Puerto local predeterminado |
| --- | --- | --- | --- |
| frontend-angular | Angular 21, Material, TypeScript, Nginx | 80 | 4200 |
| ms-usuarios | Java 17, Spring Boot 3.2, JWT, BCrypt, SMTP | 8081 | 8081 con el archivo de desarrollo |
| ms-cuentas | Spring Boot, JPA, movimientos atómicos | 8082 | 8082 con el archivo de desarrollo |
| ms-transacciones | Spring Boot, OpenFeign, antifraude | 8083 | 8083 con el archivo de desarrollo |
| ms-prestamos | Spring Boot, OpenFeign, pagos idempotentes | 8084 | 8084 con el archivo de desarrollo |
| ms-auditoria | Spring Boot, recepción deduplicada y consulta de eventos | 8085 | 8185 con el archivo de desarrollo |
| MySQL | MySQL 8, cinco esquemas, Flyway | 3306 | 3307 con el archivo de desarrollo |
| Mailpit | Correo de desarrollo | 8025 web, 1025 SMTP | 8025 web |

El navegador usa `/api`; Nginx enruta las peticiones a cada microservicio. Los
servicios propagan identidad y autentican sus llamadas internas. Cada módulo tiene
su propia base de datos. Las transferencias se aplican de forma atómica en cuentas;
los reintentos conservan claves de operación para evitar duplicados. La auditoría
se entrega desde un outbox persistente.

## Estructura del repositorio

- `ms-usuarios/` gestiona identidad, roles, sesiones y notificaciones.
- `ms-cuentas/`, `ms-transacciones/` y `ms-prestamos/` implementan la
  operativa de cuentas, movimientos, alertas y préstamos.
- `ms-auditoria/` recibe eventos y permite la consulta administrativa.
- `frontend-angular/` contiene la interfaz y la configuración de Nginx.
- `docs/`, `scripts/` y `.github/workflows/` contienen la documentación,
  las pruebas de integración y la configuración de CI.
- `docs/screenshots/` contiene las capturas de demostración del sistema.

## Demostración local

Requiere Git y Docker con contenedores Linux y Compose v2.

### 1. Clonar el repositorio

```powershell
git clone https://github.com/TheCodeKen/sistema-fintech-backend.git
cd sistema-fintech-backend
```

### 2. Configurar el entorno e iniciar los servicios

Desde la raíz del repositorio:

```powershell
# Crear el archivo .env únicamente si no existe.
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
}

# Configurar contraseñas y secretos en .env.
# Iniciar los servicios.
docker compose up -d --build --wait --wait-timeout 240
```

### 3. Acceder a la aplicación

Una vez iniciados los servicios, abrir:

- **FinTechPro:** http://127.0.0.1:4200
- **Mailpit:** http://127.0.0.1:8025

> Estas direcciones corresponden al entorno local del equipo donde se ejecuta Docker. No son enlaces a una demostración pública alojada en Internet.

El perfil local `dev` inicializa cuentas de demostración para `ADMIN` y `CLIENTE`.
Consulta la inicialización de desarrollo en `ms-usuarios`. Las cuentas bancarias
se abren y activan desde la interfaz.

La demo publica Angular en `127.0.0.1:4200` y Mailpit en
`127.0.0.1:8025`. MySQL, SMTP y los cinco backends se comunican por la red
Docker. Cambia `FRONTEND_PORT` y `MAIL_UI_PORT` para usar otros puertos,
como `4300` y `8125` en el stack de verificación.

Mailpit captura el correo de recuperación. Compose obtiene el puerto del
enlace a partir de `FRONTEND_PORT`. Si tu `.env` ya contiene
`PASSWORD_RESET_FRONTEND_URL`, actualiza esa URL para usar el puerto de
Angular o elimina la entrada para usar el valor calculado.

### Variables de entorno

- Sustituye los ejemplos de `MYSQL_ROOT_PASSWORD`, `MYSQL_PASSWORD`,
  `JWT_SECRET` e `INTERNAL_SERVICE_KEY` por valores únicos de uso local.
  La clave de firma JWT debe tener al menos 32 bytes. Mantén `.env` fuera de Git.
- `MYSQL_USER` define la cuenta MySQL de la aplicación. `FRONTEND_PORT` y
  `MAIL_UI_PORT` controlan los accesos de la demo. `MYSQL_PORT` y
  `PORT_8081` a `PORT_8085` se usan con el archivo de desarrollo.
- `AI_ENABLED`, `AI_PROVIDER` y `OLLAMA_MODEL` controlan el asistente.
  Para Ollama local deja `OPENAI_API_KEY` vacía.

## Desarrollo desde el host

Incluye `docker-compose.dev-ports.yml` para habilitar los puertos locales
de los backends y MySQL. Para usar `ng serve`, inicia estos servicios sin
el frontend de Docker:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev-ports.yml up -d --build --wait ms-usuarios ms-cuentas ms-transacciones ms-prestamos ms-auditoria mailpit
Set-Location frontend-angular
npm ci
npm start
```

MySQL arranca como dependencia. Si ya está activo el frontend de Docker
en el mismo puerto, inicia Angular con `npm start -- --port 4201` y
configura `PASSWORD_RESET_FRONTEND_URL` con la URL de ese servidor y la
ruta `/reset-password` antes de iniciar el backend.

El proxy de Angular usa los puertos de la tabla. Si personalizas
`PORT_8081` a `PORT_8085`, define los mismos valores en la sesión que
ejecuta `npm start`. Compose lee `.env` y el proceso de Angular lee las
variables de la sesión. Por ejemplo, si configuras `PORT_8085=8285` en
`.env`, ejecuta `$env:PORT_8085 = '8285'` antes de iniciar Angular.
El puerto interno de auditoría sigue siendo `8085`. En el host se usa
`8185` de forma predeterminada para evitar el puerto `8085` de Veterinaria.

## Autenticación y seguridad de la demo

Las API protegidas esperan un JWT Bearer con una sesión válida. Los roles
`ADMIN` y `CLIENTE` limitan las operaciones según las
[reglas de autorización](docs/FASE-0-REGLAS-AUTORIZACION.md). La consulta de
auditoría requiere `ADMIN`. En `ms-auditoria`, Spring Security usa
`STATELESS` y tiene deshabilitados HTTP Basic y Form Login.

Compose publica Angular y Mailpit en loopback. Los servicios se llaman por
DNS en la red Docker y autentican sus intercambios internos. Nginx devuelve
`404` en las rutas internas identificadas de sesión, movimientos,
obligaciones, notificaciones y recepción de auditoría.

## Documentación y pruebas

- [Guía de operación, instalación local, contratos y despliegue](docs/OPERACION.md).
- [Reglas de autorización](docs/FASE-0-REGLAS-AUTORIZACION.md).
- [Checklist manual de QA](docs/FASE-11-QA-CHECKLIST.md).
- [Colección Postman actualizada](FinTechPro.postman_collection.json).
- [Prueba de integración reproducible](scripts/smoke_test.py).
- [Pipeline de CI](.github/workflows/verify.yml).

Para las pruebas locales necesitas JDK 17, Maven, Node.js 20.19 o superior
dentro de la serie 20 y Chrome para las pruebas de Angular.

```powershell
mvn -f ms-usuarios/pom.xml verify
mvn -f ms-cuentas/pom.xml verify
mvn -f ms-transacciones/pom.xml verify
mvn -f ms-prestamos/pom.xml verify
mvn -f ms-auditoria/pom.xml verify
cd frontend-angular
npm ci
npm run build
npm test -- --watch=false --browsers=ChromeHeadless
```

Las pruebas de integración crean datos financieros de demostración. Ejecutarlas
solo en un proyecto Compose y una base desechables, conforme a la guía de operación.

## Limitaciones conocidas

El perfil `dev` inicializa cuentas de demostración y usa HTTP local.
Utiliza datos ficticios. El sistema no procesa pagos reales ni cuenta con
certificación para producción. El asistente depende de la disponibilidad
del modelo. La red Docker compartida permite que los contenedores se
comuniquen directamente, mientras Nginx filtra las rutas servidas al navegador.

## Detalle de préstamos

Cronograma mensual, historial de pagos, vencimientos y cancelación con permisos:
[reglas y verificación](docs/PRESTAMOS.md).

## Detalle de transacciones

Revisión previa, recuperación de reintentos, movimientos vinculados y comprobantes PDF:
[reglas y verificación](docs/TRANSACCIONES.md).

## Notificaciones personales

Campana con contador, buzón privado, avisos de movimientos y préstamos, vencimientos y lectura individual o masiva:
[reglas y verificación](docs/NOTIFICACIONES.md).

## Asistentes de IA

Panel para clientes y administradores con herramientas de consulta autorizadas y orientación de formularios.

La configuración actual utiliza Ollama local, sin clave ni cargos de API; OpenAI es opcional. No se incluyen respuestas ficticias si el modelo no está disponible.

[Capacidades y permisos](docs/IA.md).

## IA local con Ollama

Para Ollama con CPU, agrega `-f docker-compose.ollama.yml` después de
`-f docker-compose.yml`. Para una GPU NVIDIA compatible con Docker, agrega
también `-f docker-compose.ollama.gpu.yml` al final. Activa el asistente y
prepara el modelo según la [guía de Ollama](docs/OLLAMA.md). El puerto de
Ollama permanece en loopback.

## Auditoría independiente

`ms-auditoria` recibe eventos persistentes de los cuatro productores y sirve la consulta administrativa.

[Migración del historial, recuperación, estado y respaldo comprobable](docs/AUDITORIA.md).

## Operación programada

Monitoreo cada cinco minutos y respaldo diario de Auditoría con restauración de prueba. La copia cifrada externa y los avisos por SMTP requieren configurar sus destinos.

[Estado, instalación y configuración](docs/OPERACIONES.md).

## Flujos de clientes y administradores

Formularios con confirmación, recuperación ante errores y permisos por rol.

[Recorridos revisados, pruebas y límites](docs/FLUJOS.md).

## Manual de estudio y reconstrucción

Cinco tomos con arquitectura, instalación, backend, frontend, IA, operación, sesiones y referencia del código.

Los PDF están en `output/pdf/` y sus fuentes editables en [docs/manual](docs/manual/LEEME.md).

## Equipo

Proyecto académico desarrollado en CIBERTEC.

**Integrantes:**

- Hugo Alexander Loza Torres.
- Ketty Grandez Ushiñahua.
- Ricardo Lucas Ascue Culquicondor.
- Frank Keny Aguirre Balcazar.

**Docente:** Ronald Castillo.
