# DBI project: MongoDB vs. PostgreSQL

See [docs/mongo.md](docs/mongo.md) for the embedded model, the seeder and how to run it,
and [docs/cloud.md](docs/cloud.md) for the local vs. cloud comparison (Neon + MongoDB Atlas).

# Building the Project:

## Nix
Nix is needed to fetch the correct `maven` `jdk` versions.

```sh
nix develop # installs correct maven and jdk in new shell
```
or
```sh
nix profile add .#all # installs the packages permanently (also in the current shell)
```

## Maven
You can build the project with

```sh
mvn compile
```

## Docker
Run the application with PostgreSQL:

```sh
docker compose up --build
```

The application is available at `http://localhost:8080`.

# OIDC Authentication

The app ships with Spring Security. When no OIDC environment variables are set it starts in open/dev mode (no auth enforced).

To enable authentication, register a client with your OpenID provider (e.g. Keycloak, Auth0) and uncomment the OIDC block in `docker-compose.yml`, filling in your values:

```yaml
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT-ID: <client-id>
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT-SECRET: <client-secret>
SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_SCOPE: openid,profile,email
SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER-URI: https://<your-issuer>
SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER-URI: https://<your-issuer>
```

- **Web UI** (`/ext/**`) — redirects to the provider's login page; `preferred_username` (or `email`) is used to look up or auto-create the local user on first login.
- **REST API** (`/api/**`) — expects a JWT `Authorization: Bearer <token>` header issued by the same provider.
- Swagger UI and actuator endpoints are always public.

# Assignment:
[![Review Assignment Due Date](https://classroom.github.com/assets/deadline-readme-button-22041afd0340ce965d47ae6ef1cefeee28c7c493a6346c4f15d667ab976d596c.svg)](https://classroom.github.com/a/t7_8jG5-)
