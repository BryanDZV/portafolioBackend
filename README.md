# Backend del Portafolio

[![CI](https://github.com/BryanDZV/portafolioBackend/actions/workflows/ci.yml/badge.svg)](https://github.com/BryanDZV/portafolioBackend/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-4169E1)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

API REST que alimenta mi portafolio personal. Me permite agregar, actualizar y eliminar proyectos desde una base de datos en lugar de editar archivos HTML a mano. Los visitantes pueden ver todo mi trabajo, pero solo yo puedo hacer cambios.

**Web pública:** [portafolio.bryanzavala.com](https://portafolio.bryanzavala.com/es) · **Frontend:** [BryanDZV/Portafolio](https://github.com/BryanDZV/Portafolio)

## Índice

- [Qué problema resuelve](#qué-problema-resuelve)
- [Cómo funciona](#cómo-funciona)
- [Tecnologías y por qué elegí cada una](#tecnologías-y-por-qué-elegí-cada-una)
- [Patrones de arquitectura que usé](#patrones-de-arquitectura-que-usé)
- [Modelo de datos](#modelo-de-datos)
- [Endpoints de la API](#endpoints-de-la-api)
- [Cómo ejecutarlo localmente](#cómo-ejecutarlo-localmente)
- [Despliegue y CI/CD](#despliegue-y-cicd)
- [Estrategia de manejo de errores](#estrategia-de-manejo-de-errores)
- [Medidas de seguridad](#medidas-de-seguridad)
- [Qué agregaría después](#qué-agregaría-después)

## Qué problema resuelve

Un portafolio es algo vivo. Cada vez que termino un proyecto quiero mostrarlo en mi página web. Antes de que existiera este backend, tenía que abrir el código, escribir los detalles del proyecto manualmente y volver a desplegar todo el sitio. Eso no escala cuando construyes cosas seguido.

Esta API separa el contenido (guardado en una base de datos) de la presentación (el frontend). El frontend simplemente le pide a la API "dame todos los proyectos" y los muestra. Yo puedo agregar nuevos proyectos a través de endpoints protegidos sin tocar el código del frontend.

## Cómo funciona

Imagina que esto es la cocina de un restaurante. El frontend es el comedor donde los clientes se sientan y miran el menú. El backend es la cocina donde se prepara la comida.

- **Los clientes (visitantes)** pueden ver el menú (leer proyectos) pero no pueden entrar a la cocina.
- **El chef (yo)** tiene una llave (token JWT) que le permite entrar a la cocina para agregar, editar o quitar platillos (proyectos).
- Cada vez que alguien pide el menú, la cocina lo prepara fresco desde la base de datos.
- Si alguien toca la puerta de la cocina 11 veces en un minuto, la puerta se bloquea por un rato (límite de peticiones).
- Si alguien intenta pedir un platillo que no existe, la cocina responde claramente en lugar de colapsar.

### El mapa completo

```mermaid
flowchart LR
    V[Visitante] --> F[Frontend Next.js]
    A[Administrador] --> F
    F -->|Peticiones HTTP y JSON| B[Backend Spring Boot]
    B -->|Proyectos y administrador| D[(PostgreSQL)]
    B -->|Sube las capturas| C[Cloudinary]
    C -->|URL de la imagen| B
```

El navegador nunca habla con la base de datos. Todo pasa por el backend, que decide quién puede leer y quién puede escribir.

## Tecnologías y por qué elegí cada una

| Tecnología | Qué hace | Por qué está |
|---|---|---|
| Java 21 | Lenguaje de programación | El tipado fuerte atrapa errores antes de que lleguen a producción. Tiene un ecosistema enorme de librerías. Es el estándar de la industria para sistemas backend. |
| Spring Boot 3.4 | Framework | Se encarga de todo el cableado (HTTP, conexión a base de datos, seguridad) para que yo me concentre en la lógica de negocio. Convención sobre configuración significa menos código. |
| PostgreSQL | Base de datos | Base de datos relacional que maneja bien los datos estructurados. Tiene capa gratuita en Render. Las transacciones ACID mantienen los datos consistentes. |
| Spring Security + JWT | Autenticación | JWT (JSON Web Token) es un token autosuficiente. El servidor no necesita recordar quién inició sesión. El token en sí mismo prueba tu identidad. Al no tener estado, escala horizontalmente sin sesiones pegajosas. |
| Cloudinary | Alojamiento de imágenes | Guarda y optimiza las capturas de los proyectos. La capa gratuita cubre las necesidades de un portafolio. Maneja el redimensionamiento y la entrega vía CDN automáticamente. |
| Bucket4j | Límite de peticiones | Implementa el algoritmo del cubo de fichas (token bucket). Cada dirección IP recibe 10 fichas por minuto. Si las gastas todas, esperas. Protege el servidor de abusos sin bloquear el tráfico legítimo. |
| SpringDoc OpenAPI (Swagger) | Documentación de la API | Genera documentación interactiva automáticamente desde anotaciones en el código. Los desarrolladores del frontend pueden probar los endpoints directamente en el navegador en /swagger-ui.html. |
| Spring Boot Actuator | Monitoreo | Expone endpoints de salud y métricas del servidor. Es lo que usa el "despertador" para saber si el backend está vivo. |
| Docker | Contenedores | Empaqueta la aplicación con su entorno exacto. Funciona igual en mi laptop y en la nube. Se acabó el "en mi máquina si funciona". |
| GitHub Actions | CI/CD | Automatiza tareas en cada push: compilar, probar y validar que la imagen Docker se construye. También corre el "despertador" que mantiene vivo el servicio en Render. |
| Lombok | Generación de código | Elimina el código repetitivo (getters, setters, builders, constructores) mediante anotaciones. Menos código que leer y mantener. |
| JPA / Hibernate | Acceso a base de datos | Mapea objetos Java directamente a tablas de la base de datos. Yo escribo clases Java, Hibernate escribe el SQL. Nada de armar consultas a mano para el CRUD básico. |
| Maven | Herramienta de construcción | Maneja las dependencias y compila el proyecto de forma consistente. El wrapper (mvnw) permite que cualquiera compile sin instalar Maven globalmente. |

## Patrones de arquitectura que usé

### Arquitectura por capas

Cada carpeta tiene un único trabajo y no sabe cómo funcionan las otras internamente.

```
controller/    -> Recibe peticiones HTTP, envía respuestas. Cero lógica de negocio.
service/       -> Reglas de negocio y orquestación. Habla con los repositorios.
repository/    -> Acceso a base de datos. Extiende JpaRepository para tener CRUD gratis.
model/         -> Tablas de la base de datos como objetos Java (entidades).
dto/           -> Data Transfer Objects. Lo que el cliente envía y recibe.
exception/     -> Excepciones personalizadas y el manejador global de errores.
security/      -> Creación de JWT, validación y filtrado de peticiones.
config/        -> Beans y configuración del framework (CORS, Swagger, Cloudinary).
```

Esto significa que podría cambiar PostgreSQL por MySQL sin tocar los controladores ni los servicios. Los cambios se quedarían en la configuración, el driver y las migraciones de Flyway.

```mermaid
flowchart TD
    P[Petición HTTP] --> C[Controller<br/>recibe y responde]
    C --> S[Service<br/>reglas de negocio]
    S --> R[Repository<br/>acceso a datos]
    R --> D[(PostgreSQL)]
    S --> CS[CloudinaryService<br/>sube imágenes]
    CS --> CL[Cloudinary]
    C -. si hay un error .-> G[GlobalExceptionHandler]
    S -. si hay un error .-> G
    G --> J[Respuesta JSON de error]
```

### Manejo global de excepciones

En lugar de envolver cada método del controlador en try-catch, todos los errores fluyen hacia un solo lugar: `GlobalExceptionHandler`. Atrapa las excepciones, las registra en el log y devuelve una respuesta JSON consistente.

Toda respuesta de error tiene la misma forma:

```json
{
  "timestamp": "2026-08-07T14:30:00",
  "status": 404,
  "error": "Not Found",
  "message": "Proyecto no encontrado con id: abc-123",
  "path": "/api/projects/abc-123"
}
```

Esto importa porque el frontend solo necesita una función para interpretar errores en lugar de adivinar qué formato tiene cada error.

### Patrón DTO

Las entidades de la base de datos (`Project`, `AdminUser`) nunca salen del backend directamente. En su lugar, viajan a través de DTOs (`ProjectRequest`, `AuthResponse`, `ApiResponse`). Esto significa que:

- Puedo cambiar el esquema de la base de datos sin romper el contrato de la API.
- Puedo validar los datos que llegan antes de que toquen la base de datos.
- Nunca expongo accidentalmente campos como la contraseña hasheada.

### Autenticación sin estado con JWT

1. El cliente envía email y contraseña a `/api/auth/login`.
2. El servidor valida las credenciales y devuelve un token JWT firmado.
3. El cliente guarda el token y lo envía en el encabezado `Authorization: Bearer <token>` en cada petición protegida.
4. `JwtFilter` intercepta cada petición, lee el encabezado, valida el token y establece el contexto de autenticación.
5. Si el token es inválido o expiró, el filtro devuelve un 401 con un mensaje claro. Si no se envía token en una ruta protegida, Spring Security rechaza la petición con un 403.

Sin sesiones. Sin cookies. Sin memoria del servidor gastada recordando quién inició sesión.

**El login y el uso del token, paso a paso:**

```mermaid
sequenceDiagram
    actor A as Administrador
    participant F as Frontend
    participant B as Backend
    participant D as PostgreSQL
    A->>F: Email y contraseña
    F->>B: POST /api/auth/login
    B->>D: Busca el usuario por email
    D-->>B: Usuario con la contraseña hasheada
    B->>B: BCrypt compara las contraseñas
    alt Credenciales correctas
        B-->>F: 200 y token JWT
        F->>B: POST /api/projects con Bearer token
        B->>B: JwtFilter valida el token
        B->>D: Guarda el proyecto
        B-->>F: 200 Proyecto creado
    else Credenciales incorrectas
        B-->>F: 401 Credenciales incorrectas
    end
```

**Los controles que pasa cada petición antes de llegar al controlador:**

```mermaid
flowchart TD
    P[Petición] --> T{¿Trae token?}
    T -->|Sí| V{¿Es válido?}
    V -->|No| E1[401 Token inválido]
    V -->|Sí| L{¿Quedan fichas<br/>para esta IP?}
    T -->|No| R{¿La ruta es pública?}
    R -->|No| E2[403 Prohibido]
    R -->|Sí| L
    L -->|No| E3[429 Demasiadas peticiones]
    L -->|Sí| C[Controller]
```

### DRY en la capa de servicio

`ProjectService` tiene métodos privados auxiliares para la lógica repetida:

- `normalizeTechStack(String)` toma un string separado por comas como `"React, Spring Boot, Docker"` y lo convierte en una lista limpia. Lo usan tanto crear como actualizar.
- `parseCategory(String)` convierte un string de categoría al enum `ProjectCategory`. Si la categoría no existe, lanza una excepción específica en lugar de un error genérico.

Si el formato del tech stack cambia algún día, lo arreglo en un solo lugar.

## Modelo de datos

```mermaid
erDiagram
    projects ||--o{ project_tech_stack : "usa"
    projects {
        uuid id PK
        varchar title
        text description
        varchar category "FRONTEND, BACKEND o FULLSTACK"
        varchar image_url
        varchar github_url
        varchar live_url
        timestamp created_at
    }
    project_tech_stack {
        uuid project_id FK
        varchar tech_stack
    }
    admin_users {
        uuid id PK
        varchar email UK
        varchar password "hash BCrypt"
    }
```

Un proyecto puede tener muchas tecnologías, por eso van en su propia tabla. `admin_users` no se relaciona con las demás: solo sirve para iniciar sesión.

## Endpoints de la API

### Públicos (sin autenticación)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| GET | `/api/health` | Verificación de salud. Devuelve 200 si el servidor está vivo. |
| GET | `/api/projects` | Devuelve todos los proyectos, ordenados del más reciente al más antiguo. |
| POST | `/api/auth/login` | Autentica al usuario y devuelve un token JWT. |

### Protegidos (requieren token JWT)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| POST | `/api/projects` | Crea un proyecto nuevo con una imagen. |
| PUT | `/api/projects/{id}` | Actualiza un proyecto existente. La imagen es opcional. |
| DELETE | `/api/projects/{id}` | Elimina un proyecto por su UUID. |

### Documentación

Con el servidor corriendo, visita:

```
http://localhost:8080/swagger-ui/index.html
```

Ahí ves cada endpoint, el cuerpo esperado de la petición, las posibles respuestas y puedes probarlos directamente desde el navegador.

## Cómo ejecutarlo localmente

La base de datos corre en Docker y el backend se arranca desde el editor. No hace falta instalar PostgreSQL: las tablas las crea Flyway y los proyectos de ejemplo los mete el seeder.

```mermaid
flowchart LR
    A[docker compose up -d] --> B[(PostgreSQL vacío)]
    B --> C[Arranca Spring Boot<br/>con perfil dev]
    C --> D[Flyway crea<br/>las tablas]
    D --> E[El seeder mete<br/>los proyectos]
    E --> F[API lista en<br/>localhost:8080]
```

### Lo que necesitas

- Git
- Docker Desktop, abierto
- Java 21 (recomendado Eclipse Temurin)
- Un editor, por ejemplo IntelliJ IDEA
- Una cuenta de Cloudinary, solo si vas a subir imágenes (la capa gratuita funciona)

Maven no hace falta: el proyecto incluye el wrapper `mvnw`.

### Preparar un PC nuevo (solo la primera vez)

1. **Clona el repositorio**

```bash
git clone https://github.com/BryanDZV/portafolioBackend.git
cd portafolioBackend
```

2. **Crea el archivo `.env`**

```bash
cp .env.example .env
```

Este archivo está en `.gitignore`, así que no viaja con el clone y hay que crearlo en cada PC. Solo hay que rellenar estos valores:

| Variable | Qué poner en local |
|---|---|
| `DB_PASSWORD` | Una contraseña inventada, por ejemplo `root`. No es la de producción. |
| `JWT_SECRET` | Una clave aleatoria de 32 caracteres o más. En Git Bash: `openssl rand -hex 32` |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Los de tu cuenta. Para arrancar sin subir imágenes valen los de ejemplo. |

El resto se deja como viene. Escribe los valores sin comillas y sin espacios alrededor del `=`.

> **Nota:** `JWT_SECRET` debe tener al menos 32 caracteres (256 bits) porque el token se firma con HS256. Si olvidas crearlo, la aplicación falla al arrancar con un mensaje indicando la variable que falta. Eso es intencional (fail-fast): es mejor detenerse que arrancar con una clave débil.

3. **Levanta la base de datos**

```bash
docker compose up -d
docker compose ps
```

Espera a que el contenedor `portafolio-postgres` aparezca como `healthy`.

4. **Activa el perfil `dev` en IntelliJ**

En **Edit Configurations > PortafolioBackendApplication > Active profiles**, escribe `dev` y guarda.

Hay que hacerlo aquí porque Spring lee el `.env` cuando ya ha empezado a arrancar: las contraseñas y claves sí las coge, pero `SPRING_PROFILES_ACTIVE` escrito en ese archivo no activa el perfil.

El perfil `dev` crea los proyectos de ejemplo (`src/main/resources/seed/projects.json`) y un administrador de pruebas (`DevDataSeeder`). Nunca se usa en producción.

5. **Arranca el backend** con el botón verde de IntelliJ. En la consola debe aparecer:

```
The following 1 profile is active: "dev"
Started PortafolioBackendApplication
```

6. **Prueba que funcione**

- `http://localhost:8080/api/health` debe mostrar `"Backend activo y funcionando"`
- `http://localhost:8080/api/projects` debe devolver los proyectos de ejemplo

### El día a día

```bash
git pull
docker compose up -d
```

Después, botón verde en IntelliJ. Al terminar, `docker compose down` apaga la base de datos sin borrar los datos.

### Arrancar desde la terminal, sin IntelliJ

```bash
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

En PowerShell es `.\mvnw` en lugar de `./mvnw`.

O compila y ejecuta el JAR (en Git Bash, Mac o Linux):

```bash
./mvnw clean package -DskipTests
java -jar target/*.jar --spring.profiles.active=dev
```

### Qué viaja con el clone y qué no

| Viaja en GitHub | No viaja |
|---|---|
| El código | El archivo `.env` |
| `docker-compose.yml` (crea la base de datos) | Los datos creados desde el panel en local |
| Las migraciones de Flyway (crean las tablas) | La configuración de IntelliJ |
| `seed/projects.json` (proyectos de ejemplo) | |

Para tener un proyecto de ejemplo en todos los PC, hay que añadirlo a `projects.json`. El seeder solo actúa si la tabla de proyectos está vacía.

### Si algo falla

| Qué pasa | Qué hacer |
|---|---|
| `/api/projects` devuelve `[]` | Mira la consola. Si pone `No active profile set`, falta el perfil `dev` (paso 4). |
| `password authentication failed` | PostgreSQL guarda la contraseña la primera vez que se crea. Si la cambiaste después en el `.env`, reinicia la base de datos con el comando de abajo. |
| El puerto `5432` está ocupado | Hay otro PostgreSQL funcionando en el PC. Páralo y repite el paso 3. |
| `Could not resolve placeholder` | Falta en el `.env` la variable que indica el mensaje. |
| No conecta con Docker | Docker Desktop no está abierto. |

Para borrar la base de datos local y empezar de cero:

```bash
docker compose down -v
docker compose up -d
```

> **Cuidado:** `-v` borra todos los datos locales. No afecta a producción.

## Despliegue y CI/CD

### Cómo se despliega

El proyecto está desplegado en **Render** con auto-deploy desde GitHub. Eso significa que cada vez que hago `git push` a la rama `master`, Render detecta el cambio, reconstruye la aplicación con el `Dockerfile` y la vuelve a publicar. Yo no tengo que tocar nada.

El `Dockerfile` tiene dos etapas:

1. **Etapa de construcción**: compila la aplicación usando una imagen de Maven.
2. **Etapa de ejecución**: copia solo el JAR en una imagen ligera de Java Alpine.

Esto mantiene la imagen final pequeña y rápida de desplegar.

```mermaid
flowchart LR
    P[git push a master] --> G[GitHub]
    G --> CI[GitHub Actions]
    CI --> T[Compila y pasa las pruebas]
    T --> I[Construye la imagen Docker]
    G --> R[Render]
    R --> K[Construye con el Dockerfile]
    K --> W[API publicada]
```

### El "despertador" (por qué Render no se apaga)

Render en su plan gratuito **duerme** los servicios que llevan unos 15 minutos sin recibir peticiones. Cuando alguien entra a mi portafolio después de ese tiempo, la primera petición tarda varios segundos en responder porque el servidor tiene que "despertarse".

Para evitarlo, tengo dos piezas trabajando juntas:

1. **Un cron job en la web** que hace pings al backend desde las 8:00 hasta las 00:00. Esto mantiene el servicio despierto durante el día.
2. **Un "despertador" en GitHub Actions** (`wake-up.yml`) que hace un único ping a las 7:50, justo antes de que arranque el cron de la web. Así, cuando el cron empieza a las 8:00, el servidor ya está despierto y no se pierde el primer ping.

El despertador es un workflow de GitHub Actions que se ejecuta con un cron (`50 7 * * *`) y hace un `curl` al endpoint `/api/health` con un tiempo de espera de 2 minutos, para darle tiempo a Render a encenderse por completo.

### Integración continua (CI)

Además del despertador, tengo un workflow de CI (`ci.yml`) que se ejecuta en cada push y en cada pull request. Hace dos cosas en orden:

1. **Compila y ejecuta las pruebas** con Maven, usando una base de datos PostgreSQL temporal que GitHub levanta solo para el test.
2. **Construye la imagen Docker** para asegurarse de que el `Dockerfile` no está roto.

Si algo falla, el workflow se marca en rojo y me avisa antes de que el código roto llegue a producción. Es una red de seguridad: no subo código que no compila o que rompe las pruebas.

## Estrategia de manejo de errores

En lugar de devolver trazas de error o páginas 500 vacías, cada error llega como JSON estructurado. Esto es lo que recibe el cliente en cada situación:

| Situación | HTTP | Campo error | Mensaje de ejemplo |
|---|---|---|---|
| Proyecto no encontrado | 404 | Not Found | Proyecto no encontrado con id: abc-123 |
| Categoría inválida | 400 | Bad Request | Categoria no valida: MOVIL |
| Falta archivo de imagen | 400 | (mapa de campos) | Falta el archivo obligatorio: image |
| Error de validación | 400 | (mapa de campos) | El nombre del proyecto es obligatorio |
| Credenciales incorrectas | 401 | Unauthorized | Credenciales incorrectas |
| Token inválido o expirado | 401 | Unauthorized | Token invalido o expirado |
| Ruta protegida sin token | 403 | Forbidden | (respuesta de Spring Security) |
| Límite de peticiones excedido | 429 | Too Many Requests | Has superado el limite de peticiones. Espera un minuto. |
| Fallo al subir archivo | 500 | Internal Server Error | Error al procesar el archivo. |
| Error inesperado | 500 | Internal Server Error | Ha ocurrido un error inesperado en el servidor. |

Los errores de validación (de `@Valid`) devuelven un mapa de campos con sus mensajes para que el frontend pueda marcar qué campo necesita corrección.

Los errores del servidor se registran internamente con la traza completa. El cliente solo ve un mensaje amigable porque exponer detalles internos es un riesgo de seguridad.

## Medidas de seguridad

- **Contraseñas hasheadas**: Las contraseñas se guardan con BCrypt. Aunque la base de datos se filtre, las contraseñas no se pueden leer.
- **Expiración de JWT**: Los tokens expiran después de 24 horas. Luego de eso, hay que iniciar sesión de nuevo.
- **Límite de peticiones**: Cada dirección IP recibe 10 peticiones por minuto. Si lo excede, recibe un 429 por el resto del minuto.
- **CORS**: Solo los orígenes configurados pueden llamar a la API. Se configura mediante la variable de entorno `ALLOWED_ORIGIN`.
- **Mensajes de error genéricos**: Los intentos de inicio de sesión fallidos dicen "Credenciales incorrectas" sin importar si el email existe o no. Esto evita que atacantes descubran correos válidos.
- **Secretos fuera del código**: Las credenciales de Cloudinary, la clave JWT y las contraseñas nunca están hardcodeadas. Se leen de variables de entorno (`.env` en local, variables de Render en producción) mediante `@Value`. El archivo `.env` está en `.gitignore` y solo se sube un `.env.example` de plantilla sin secretos reales.
- **Migraciones con Flyway**: Los cambios del esquema son scripts SQL versionados en `src/main/resources/db/migration`. Hibernate usa `validate`, así que comprueba las tablas pero nunca las modifica.
- **Validación de entradas**: Todos los DTOs usan anotaciones de validación (`@NotBlank`, `@Size`, `@Pattern`) para asegurar que los datos que llegan cumplen con las reglas antes de tocar la base de datos.

## Qué agregaría después

- Pruebas de integración para la capa de servicio usando una base de datos H2 en memoria.
- Rotación de token de refresco para que los usuarios sigan conectados más tiempo sin volver a meter credenciales.
- Paginación en el endpoint de proyectos por si el portafolio crece a decenas de entradas.
- Una tarea programada para limpiar los cubos de rate limiting expirados y que la memoria no crezca para siempre.
 