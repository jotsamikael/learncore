# LEARNCORE - Multi-tennant E-learning plateform

![Project banner](banner.png)

A multi-tenant project designed to be a universal backend infrastructure for multiple e-learning plateforms 
> **Images in this README:** keep `banner.png` 


## Requirements

- Java **21**
- Maven **3.9+**

## Run

```bash
mvn spring-boot:run
```

Default server: `http://localhost:8088`

### Single JAR (backend + Angular UI)

```bash
mvn clean package
java -jar target/learncore-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

- Builds the Angular app (`frontend/dist/velzon/browser`) and copies it into `classpath:/static` inside the JAR.
- Open **`http://localhost:8080/`** for the Angular app.
- REST APIs are at **`http://localhost:8080/api/v1`**; Swagger UI at **`http://localhost:8080/swagger-ui.html`**.

- Skip frontend build (API-only JAR): `mvn clean package -Dskip.npm=true`
- If Angular output folder changes, update the `copy-resources` directory in `pom.xml`.

### Angular dev server (hot reload)

From `frontend/`:

```bash
npm install
npm start
```

This runs `ng serve` with **`proxy.conf.json`**: `/api`, `/swagger-ui`, and `/v3` are proxied to `http://localhost:8080`. Start Spring Boot separately, then use the CLI URL (usually `http://localhost:4200`).

### Using the UI

1. Open `http://localhost:4200` while Spring Boot runs on `http://localhost:8088`.


## API

Base path: `/api/v1`

### Accounts and emails

An email is unique inside a tenant, and among platform users. The same person can have an account in several tenants.
`auth/staff/login`, `auth/forgot-password` and `auth/resend-activation` accept an optional `?tenant=<slug>`.
When staff credentials match several accounts, login answers 409 with a `tenants` map (slug to name) to choose from.

## Configuration

### Secrets

Tracked config files (`src/main/resources/application-*.yml`) contain no secrets, only `${ENV_VAR}` placeholders:
`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET_KEY`, `STAFF_DEFAULT_PASSWORD`, `SUPER_ADMIN_EMAIL`,
`SUPER_ADMIN_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`.

For local development, copy `config/application-dev.yml.example` to `config/application-dev.yml` and fill it in.
That file is gitignored, and Spring Boot loads it automatically when the app runs from this folder.
In other environments, set the environment variables instead.

### Database migrations (Flyway)

The schema is managed by Flyway (`src/main/resources/db/migration`); Hibernate only validates it (`ddl-auto: validate`).

- To change the schema: change the entity **and** add a new `V<n>__description.sql`. Never edit a migration that has already run.
- `SchemaDdlExportTool` prints the DDL Hibernate expects, which helps when writing a migration:
  `mvnw test -Dskip.npm=true -Dtest=SchemaDdlExportTool -Dddl.out=target/schema.sql`
- Databases created before Flyway are marked as version 1 on first start (`baseline-on-migrate`) and receive only later migrations.

### Tests

- `mvnw test` runs on in-memory H2 (profile `test`) and never touches MySQL.
- `MySqlMigrationIT` checks the migrations and MySQL-specific behaviour on a real server. It creates and drops its own scratch database:
  `mvnw test -Dskip.npm=true -Dtest=MySqlMigrationIT -Dit.mysql.url=jdbc:mysql://localhost:3306 -Dit.mysql.user=root -Dit.mysql.password=`

## Limits


## OpenAPI / Swagger UI

With springdoc on the classpath, after startup open:

- `http://localhost:8088/swagger-ui.html`  
  (or the redirect target shown in the console, e.g. `/swagger-ui/index.html`)

## Stack

- Spring Boot **4.0.x**
- springdoc-openapi **3.x** for API docs
- Mysql 8.0.13 or later
- Lombok

## License

Add your license here if applicable.
