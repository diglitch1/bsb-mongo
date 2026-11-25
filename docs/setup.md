# Setup

## Prerequisites

This project uses Nix for tooling. Run `nix develop` to drop into a shell with the correct JDK and Maven, or `nix profile add .#all` to install them permanently.

## Running with Docker

```sh
docker compose up --build
```

Starts the app and a PostgreSQL container. Available at http://localhost:8080.

## Building locally

```sh
mvn compile
mvn test          # needs Docker running (Testcontainers)
mvn verify        # compile + test + JaCoCo coverage report
```

To enforce the 85% coverage threshold:

```sh
mvn verify -P coverage-check
```

To reformat code (Palantir Java Format):

```sh
mvn spotless:apply
```

## Environment variables

Minimum required for a local run without Docker:

```
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/bsb
SPRING_DATASOURCE_USERNAME=bsb
SPRING_DATASOURCE_PASSWORD=bsb
```

OIDC auth is optional. When the OIDC env vars are not set, the app starts without enforced authentication. Set these to enable it:

```
OIDC_ISSUER_URI=<issuer URL>
OIDC_CLIENT_ID=<client id>
OIDC_CLIENT_SECRET=<client secret>
```

## Extension

Load the `extension/` folder in Firefox via `about:debugging > This Firefox > Load Temporary Add-on`. It connects to `localhost:8080` by default.
