# Depósito del colegio · API

Inventario del depósito de limpieza: kárdex valorizado por producto, lotes con vencimiento, entregas por área o al personal, devoluciones, bajas, ajustes, períodos por área y consolidado mensual. El saldo no se guarda: se calcula sumando movimientos.

## Stack

| Elemento | Valor |
|---|---|
| Java | 17 |
| Spring Boot | 3.2.1 |
| Base | MySQL 8 (`deposito_colegio`) |
| Migraciones | Flyway (`V1` a `V4`) |
| Seguridad | JWT HS384 + BCrypt, roles ADMIN y USER |
| Documentación | springdoc / Swagger UI (solo desarrollo) |
| Excel | Apache POI 5.2.5 |

## Requisitos

- JDK 17
- MySQL 8 en marcha
- Variables de entorno (ver abajo)

## Variables

| Variable | Uso | Obligatoria en prod |
|---|---|---|
| `DB_URL` | JDBC de la base | Sí |
| `DB_USER` | Usuario de MySQL | Sí |
| `DB_PASSWORD` | Clave de MySQL | Sí |
| `JWT_SECRET` | Base64 de al menos 32 bytes | Sí |
| `CORS_ALLOWED_ORIGINS` | Orígenes del front, separados por coma | Sí |

En desarrollo hay valores por defecto en `application.properties`. **En producción no**: `application-prod.properties` exige todas.

## Levantar en desarrollo

```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk-17"
$env:DB_USER="root"
$env:DB_PASSWORD="tu-clave"
.\mvnw.cmd spring-boot:run
```

- API: `http://localhost:8081`
- Swagger: `http://localhost:8081/swagger-ui.html`
- Flyway crea el esquema y siembra roles, usuarios, áreas y los 46 productos.

## Base de demo

`src/main/resources/db/demo/seed-demo.sql` carga la presentación: cinco personas, el inventario inicial real de mayo 2026 (44 lotes, 963 unidades), dos entregas de área, una al personal, una devolución, una baja, un ajuste y los períodos.

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p `
    --default-character-set=utf8mb4 deposito_colegio `
    -e "source src/main/resources/db/demo/seed-demo.sql"
```

Deja a `hermana` y `mary` con la clave `Deposito2026` y sin cambio forzado. **No es una migración y no se ejecuta en producción.**

## Pruebas

```powershell
.\mvnw.cmd test
```

155 pruebas. Las reglas de negocio llevan el código en el nombre (`_rn02`, `_rn10`, etc.).

## Endpoints principales

| Método | Ruta | Rol |
|---|---|---|
| POST | `/api/usuario/login` · `/refresh` | público |
| GET | `/api/productos` · `/{id}` · `/{id}/kardex` · `/{id}/lotes` | ambos |
| POST/PUT | `/api/productos` · `/api/productos/importar` (plantilla, previsualizar, confirmar) | ADMIN |
| GET/POST/PUT | `/api/areas` · `/api/personas` | lectura ambos, escritura ADMIN |
| POST | `/api/ingresos` · `/api/entregas` · `/api/devoluciones` · `/api/bajas` | ambos (ingreso ADMIN) |
| POST | `/api/ajustes` | ADMIN |
| GET/POST | `/api/periodos` · `/api/periodos/cerrar` | lectura ambos, cierre ADMIN |
| GET | `/api/consolidado?mes=AAAA-MM` · `/exportar` | ADMIN |
| GET/POST | `/api/inventario-inicial` | ADMIN |

Las respuestas de éxito usan `{ "object": ..., "mensaje": "..." }`. Los conflictos de negocio responden 409.

## Seguridad

- Tokens con `token_use` (`access`/`refresh`) y `ver` (versión del usuario): cambiar la clave o desactivar la cuenta invalida los tokens anteriores.
- Freno de login: 5 fallos en 10 minutos por usuario e IP real de la conexión.
- Sin SQL nativo; todo JPQL con parámetros.
- Swagger apagado en producción.

## Producción

- `SPRING_PROFILES_ACTIVE=prod`
- `JWT_SECRET` propio y distinto del valor de desarrollo
- `ddl-auto=validate`: el esquema lo crea Flyway
- No ejecutar `seed-demo.sql`

El despliegue completo (compose, proxy, TLS y respaldos) está en `../deploy/`.
