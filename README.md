# Backend del Portafolio

API REST que alimenta mi portafolio personal. Me permite agregar, actualizar y eliminar proyectos desde una base de datos en lugar de editar archivos HTML a mano. Los visitantes pueden ver todo mi trabajo, pero solo yo puedo hacer cambios.

## Que problema resuelve

Un portafolio es algo vivo. Cada vez que termino un proyecto quiero mostrarlo en mi pagina web. Antes de que existiera este backend, tenia que abrir el codigo, escribir los detalles del proyecto manualmente y volver a desplegar todo el sitio. Eso no escala cuando construyes cosas seguido.

Esta API separa el contenido (guardado en una base de datos) de la presentacion (el frontend). El frontend simplemente le pide a la API "dame todos los proyectos" y los muestra. Yo puedo agregar nuevos proyectos a traves de endpoints protegidos sin tocar el codigo del frontend.

## Como funciona

Imagina que esto es la cocina de un restaurante. El frontend es el comedor donde los clientes se sientan y miran el menu. El backend es la cocina donde se prepara la comida.

- **Los clientes (visitantes)** pueden ver el menu (leer proyectos) pero no pueden entrar a la cocina.
- **El chef (yo)** tiene una llave (token JWT) que le permite entrar a la cocina para agregar, editar o quitar platillos (proyectos).
- Cada vez que alguien pide el menu, la cocina lo prepara fresco desde la base de datos.
- Si alguien toca la puerta de la cocina 11 veces en un minuto, la puerta se bloquea por un rato (limite de peticiones).
- Si alguien intenta pedir un platillo que no existe, la cocina responde claramente en lugar de colapsar.

## Tecnologias y por que elegi cada una

| Tecnologia | Que hace | Por que esta |
|---|---|---|
| Java 21 | Lenguaje de programacion | El tipado fuerte atrapa errores antes de que lleguen a produccion. Tiene un ecosistema enorme de librerias. Es el estandar de la industria para sistemas backend. |
| Spring Boot 3.4 | Framework | Se encarga de todo el cableado (HTTP, conexion a base de datos, seguridad) para que yo me concentre en la logica de negocio. Convencion sobre configuracion significa menos codigo. |
| PostgreSQL | Base de datos | Base de datos relacional que maneja bien los datos estructurados. Tiene capa gratuita en Render. Las transacciones ACID mantienen los datos consistentes. |
| Spring Security + JWT | Autenticacion | JWT (JSON Web Token) es un token autosuficiente. El servidor no necesita recordar quien inicio sesion. El token en si mismo prueba tu identidad. Al no tener estado, escala horizontalmente sin sesiones pegajosas. |
| Cloudinary | Alojamiento de imagenes | Guarda y optimiza las capturas de los proyectos. La capa gratuita cubre las necesidades de un portafolio. Maneja el redimensionamiento y la entrega via CDN automaticamente. |
| Bucket4j | Limite de peticiones | Implementa el algoritmo del cubo de fichas (token bucket). Cada direccion IP recibe 10 fichas por minuto. Si las gastas todas, esperas. Protege el servidor de abusos sin bloquear el trafico legitimo. |
| SpringDoc OpenAPI (Swagger) | Documentacion de la API | Genera documentacion interactiva automaticamente desde anotaciones en el codigo. Los desarrolladores del frontend pueden probar los endpoints directamente en el navegador en /swagger-ui.html. |
| Spring Boot Actuator | Monitoreo | Expone endpoints de salud y metricas del servidor. Es lo que usa el "despertador" para saber si el backend esta vivo. |
| Docker | Contenedores | Empaqueta la aplicacion con su entorno exacto. Funciona igual en mi laptop y en la nube. Se acabo el "en mi maquina si funciona". |
| GitHub Actions | CI/CD | Automatiza tareas en cada push: compilar, probar y validar que la imagen Docker se construye. Tambien corre el "despertador" que mantiene vivo el servicio en Render. |
| Lombok | Generacion de codigo | Elimina el codigo repetitivo (getters, setters, builders, constructores) mediante anotaciones. Menos codigo que leer y mantener. |
| JPA / Hibernate | Acceso a base de datos | Mapea objetos Java directamente a tablas de la base de datos. Yo escribo clases Java, Hibernate escribe el SQL. Nada de armar consultas a mano para el CRUD basico. |
| Maven | Herramienta de construccion | Maneja las dependencias y compila el proyecto de forma consistente. El wrapper (mvnw) permite que cualquiera compile sin instalar Maven globalmente. |

## Patrones de arquitectura que use

### Arquitectura por capas

Cada carpeta tiene un unico trabajo y no sabe como funcionan las otras internamente.

```
controller/    -> Recibe peticiones HTTP, envia respuestas. Cero logica de negocio.
service/       -> Reglas de negocio y orquestacion. Habla con los repositorios.
repository/    -> Acceso a base de datos. Extiende JpaRepository para tener CRUD gratis.
model/         -> Tablas de la base de datos como objetos Java (entidades).
dto/           -> Data Transfer Objects. Lo que el cliente envia y recibe.
exception/     -> Excepciones personalizadas y el manejador global de errores.
security/      -> Creacion de JWT, validacion y filtrado de peticiones.
config/        -> Beans y configuracion del framework (CORS, Swagger, Cloudinary).
```

Esto significa que podria cambiar PostgreSQL por MySQL modificando solo la capa de repositorio. Los controladores y servicios ni se enterarian.

### Manejo global de excepciones

En lugar de envolver cada metodo del controlador en try-catch, todos los errores fluyen hacia un solo lugar: `GlobalExceptionHandler`. Atrapa las excepciones, las registra en el log y devuelve una respuesta JSON consistente.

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

Esto importa porque el frontend solo necesita una funcion para interpretar errores en lugar de adivinar que formato tiene cada error.

### Patron DTO

Las entidades de la base de datos (`Project`, `AdminUser`) nunca salen del backend directamente. En su lugar, viajan a traves de DTOs (`ProjectRequest`, `AuthResponse`, `ApiResponse`). Esto significa que:

- Puedo cambiar el esquema de la base de datos sin romper el contrato de la API.
- Puedo validar los datos que llegan antes de que toquen la base de datos.
- Nunca expongo accidentalmente campos como la contrasena hasheada.

### Autenticacion sin estado con JWT

1. El cliente envia email y contrasena a `/api/auth/login`.
2. El servidor valida las credenciales y devuelve un token JWT firmado.
3. El cliente guarda el token y lo envia en el encabezado `Authorization: Bearer <token>` en cada peticion protegida.
4. `JwtFilter` intercepta cada peticion, lee el encabezado, valida el token y establece el contexto de autenticacion.
5. Si el token falta o expiro, el filtro devuelve un 401 con un mensaje claro.

Sin sesiones. Sin cookies. Sin memoria del servidor gastada recordando quien inicio sesion.

### DRY en la capa de servicio

`ProjectService` tiene metodos privados auxiliares para la logica repetida:

- `normalizeTechStack(String)` toma un string separado por comas como `"React, Spring Boot, Docker"` y lo convierte en una lista limpia. Lo usan tanto crear como actualizar.
- `parseCategory(String)` convierte un string de categoria al enum `ProjectCategory`. Si la categoria no existe, lanza una excepcion especifica en lugar de un error generico.

Si el formato del tech stack cambia algun dia, lo arreglo en un solo lugar.

## Endpoints de la API

### Publicos (sin autenticacion)

| Metodo | Endpoint | Descripcion |
|--------|----------|-------------|
| GET | `/api/health` | Verificacion de salud. Devuelve 200 si el servidor esta vivo. |
| GET | `/api/projects` | Devuelve todos los proyectos, ordenados del mas reciente al mas antiguo. |
| POST | `/api/auth/login` | Autentica al usuario y devuelve un token JWT. |

### Protegidos (requieren token JWT)

| Metodo | Endpoint | Descripcion |
|--------|----------|-------------|
| POST | `/api/projects` | Crea un proyecto nuevo con una imagen. |
| PUT | `/api/projects/{id}` | Actualiza un proyecto existente. La imagen es opcional. |
| DELETE | `/api/projects/{id}` | Elimina un proyecto por su UUID. |

### Documentacion

Con el servidor corriendo, visita:

```
http://localhost:8080/swagger-ui/index.html
```

Ahi ves cada endpoint, el cuerpo esperado de la peticion, las posibles respuestas y puedes probarlos directamente desde el navegador.

## Como ejecutarlo localmente

La base de datos corre en Docker y el backend se arranca desde el editor. No hace falta instalar PostgreSQL: las tablas las crea Flyway y los proyectos de ejemplo los mete el seeder.

### Lo que necesitas

- Git
- Docker Desktop, abierto
- Java 21 (recomendado Eclipse Temurin)
- Un editor, por ejemplo IntelliJ IDEA
- Una cuenta de Cloudinary, solo si vas a subir imagenes (la capa gratuita funciona)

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

Este archivo esta en `.gitignore`, asi que no viaja con el clone y hay que crearlo en cada PC. Solo hay que rellenar estos valores:

| Variable | Que poner en local |
|---|---|
| `DB_PASSWORD` | Una contrasena inventada, por ejemplo `root`. No es la de produccion. |
| `JWT_SECRET` | Una clave aleatoria de 32 caracteres o mas. En Git Bash: `openssl rand -hex 32` |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Los de tu cuenta. Para arrancar sin subir imagenes valen los de ejemplo. |

El resto se deja como viene. Escribe los valores sin comillas y sin espacios alrededor del `=`.

> **Nota:** `JWT_SECRET` debe tener al menos 32 caracteres (256 bits) porque el token se firma con HS256. Si olvidas crearlo, la aplicacion falla al arrancar con un mensaje indicando la variable que falta. Eso es intencional (fail-fast): es mejor detenerse que arrancar con una clave debil.

3. **Levanta la base de datos**

```bash
docker compose up -d
docker compose ps
```

Espera a que el contenedor `portafolio-postgres` aparezca como `healthy`.

4. **Activa el perfil `dev` en IntelliJ**

En **Edit Configurations > PortafolioBackendApplication > Active profiles**, escribe `dev` y guarda.

Hay que hacerlo aqui porque Spring lee el `.env` cuando ya ha empezado a arrancar: las contrasenas y claves si las coge, pero `SPRING_PROFILES_ACTIVE` escrito en ese archivo no activa el perfil.

El perfil `dev` crea los proyectos de ejemplo (`src/main/resources/seed/projects.json`) y un administrador de pruebas (`DevDataSeeder`). Nunca se usa en produccion.

5. **Arranca el backend** con el boton verde de IntelliJ. En la consola debe aparecer:

```
The following 1 profile is active: "dev"
Started PortafolioBackendApplication
```

6. **Prueba que funcione**

- `http://localhost:8080/api/health` debe mostrar `"Backend activo y funcionando"`
- `http://localhost:8080/api/projects` debe devolver los proyectos de ejemplo

### El dia a dia

```bash
git pull
docker compose up -d
```

Despues, boton verde en IntelliJ. Al terminar, `docker compose down` apaga la base de datos sin borrar los datos.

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

### Que viaja con el clone y que no

| Viaja en GitHub | No viaja |
|---|---|
| El codigo | El archivo `.env` |
| `docker-compose.yml` (crea la base de datos) | Los datos creados desde el panel en local |
| Las migraciones de Flyway (crean las tablas) | La configuracion de IntelliJ |
| `seed/projects.json` (proyectos de ejemplo) | |

Para tener un proyecto de ejemplo en todos los PC, hay que anadirlo a `projects.json`. El seeder solo actua si la tabla de proyectos esta vacia.

### Si algo falla

| Que pasa | Que hacer |
|---|---|
| `/api/projects` devuelve `[]` | Mira la consola. Si pone `No active profile set`, falta el perfil `dev` (paso 4). |
| `password authentication failed` | PostgreSQL guarda la contrasena la primera vez que se crea. Si la cambiaste despues en el `.env`, reinicia la base de datos con el comando de abajo. |
| El puerto `5432` esta ocupado | Hay otro PostgreSQL funcionando en el PC. Paralo y repite el paso 3. |
| `Could not resolve placeholder` | Falta en el `.env` la variable que indica el mensaje. |
| No conecta con Docker | Docker Desktop no esta abierto. |

Para borrar la base de datos local y empezar de cero:

```bash
docker compose down -v
docker compose up -d
```

> **Cuidado:** `-v` borra todos los datos locales. No afecta a produccion.

## Despliegue y CI/CD

### Como se despliega

El proyecto esta desplegado en **Render** con auto-deploy desde GitHub. Eso significa que cada vez que hago `git push` a la rama `master`, Render detecta el cambio, reconstruye la aplicacion con el `Dockerfile` y la vuelve a publicar. Yo no tengo que tocar nada.

El `Dockerfile` tiene dos etapas:

1. **Etapa de construccion**: compila la aplicacion usando una imagen de Maven.
2. **Etapa de ejecucion**: copia solo el JAR en una imagen ligera de Java Alpine.

Esto mantiene la imagen final pequena y rapida de desplegar.

### El "despertador" (por que Render no se apaga)

Render en su plan gratuito **duerme** los servicios que llevan unos 15 minutos sin recibir peticiones. Cuando alguien entra a mi portafolio despues de ese tiempo, la primera peticion tarda varios segundos en responder porque el servidor tiene que "despertarse".

Para evitarlo, tengo dos piezas trabajando juntas:

1. **Un cron job en la web** que hace pings al backend desde las 8:00 hasta las 00:00. Esto mantiene el servicio despierto durante el dia.
2. **Un "despertador" en GitHub Actions** (`wake-up.yml`) que hace un unico ping a las 7:50, justo antes de que arranque el cron de la web. Asi, cuando el cron empieza a las 8:00, el servidor ya esta despierto y no se pierde el primer ping.

El despertador es un workflow de GitHub Actions que se ejecuta con un cron (`50 7 * * *`) y hace un `curl` al endpoint `/api/health` con un tiempo de espera de 2 minutos, para darle tiempo a Render a encenderse por completo.

### Integracion continua (CI)

Ademas del despertador, tengo un workflow de CI (`ci.yml`) que se ejecuta en cada push y en cada pull request. Hace tres cosas en orden:

1. **Compila y ejecuta las pruebas** con Maven, usando una base de datos PostgreSQL temporal que GitHub levanta solo para el test.
2. **Construye la imagen Docker** para asegurarse de que el `Dockerfile` no esta roto.

Si algo falla, el workflow se marca en rojo y me avisa antes de que el codigo roto llegue a produccion. Es una red de seguridad: no subo codigo que no compila o que rompe las pruebas.

## Estrategia de manejo de errores

En lugar de devolver trazas de error o paginas 500 vacias, cada error llega como JSON estructurado. Esto es lo que recibe el cliente en cada situacion:

| Situacion | HTTP | Campo error | Mensaje de ejemplo |
|---|---|---|---|
| Proyecto no encontrado | 404 | Not Found | Proyecto no encontrado con id: abc-123 |
| Categoria invalida | 400 | Bad Request | Categoria no valida: MOVIL |
| Falta archivo de imagen | 400 | (mapa de campos) | Falta el archivo obligatorio: image |
| Error de validacion | 400 | (mapa de campos) | El nombre del proyecto es obligatorio |
| Credenciales incorrectas | 401 | Unauthorized | Credenciales incorrectas |
| Token invalido o expirado | 401 | Unauthorized | Token invalido o expirado |
| Limite de peticiones excedido | 429 | Too Many Requests | Has superado el limite de peticiones. Espera un minuto. |
| Fallo al subir archivo | 500 | Internal Server Error | Error al procesar el archivo. |
| Error inesperado | 500 | Internal Server Error | Ha ocurrido un error inesperado en el servidor. |

Los errores de validacion (de `@Valid`) devuelven un mapa de campos con sus mensajes para que el frontend pueda marcar cual campo necesita correccion.

Los errores del servidor se registran internamente con la traza completa. El cliente solo ve un mensaje amigable porque exponer detalles internos es un riesgo de seguridad.

## Medidas de seguridad

- **Contrasenas hasheadas**: Las contrasenas se guardan con BCrypt. Aunque la base de datos se filtre, las contrasenas no se pueden leer.
- **Expiracion de JWT**: Los tokens expiran despues de 24 horas. Luego de eso, hay que iniciar sesion de nuevo.
- **Limite de peticiones**: Cada direccion IP recibe 10 peticiones por minuto. Si lo excede, recibe un 429 por el resto del minuto.
- **CORS**: Solo los origenes configurados pueden llamar a la API. Se configura mediante la variable de entorno `ALLOWED_ORIGIN`.
- **Mensajes de error genericos**: Los intentos de inicio de sesion fallidos dicen "Credenciales incorrectas" sin importar si el email existe o no. Esto evita que atacantes descubran correos validos.
- **Secretos fuera del codigo**: Las credenciales de Cloudinary, la clave JWT y las contrasenas nunca estan hardcodeadas. Se leen de variables de entorno (`.env` en local, variables de Render en produccion) mediante `@Value`. El archivo `.env` esta en `.gitignore` y solo se sube un `.env.example` de plantilla sin secretos reales.
- **Migraciones con Flyway**: Los cambios del esquema son scripts SQL versionados en `src/main/resources/db/migration`. Hibernate usa `validate`, así que comprueba las tablas pero nunca las modifica.
- **Validacion de entradas**: Todos los DTOs usan anotaciones de validacion (`@NotBlank`, `@Size`, `@Pattern`) para asegurar que los datos que llegan cumplen con las reglas antes de tocar la base de datos.

## Que agregaria despues

- Pruebas de integracion para la capa de servicio usando una base de datos H2 en memoria.
- Rotacion de token de refresco para que los usuarios sigan conectados mas tiempo sin volver a meter credenciales.
- Paginacion en el endpoint de proyectos por si el portafolio crece a decenas de entradas.
- Una tarea programada para limpiar los cubos de rate limiting expirados y que la memoria no crezca para siempre.
 