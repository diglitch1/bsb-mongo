# Bullshit Blocker

BSB is a backend and Firefox extension for blocking websites. Users create profiles — named rulesets containing URL match rules (regex patterns marked as blacklist or whitelist). When the extension detects a blocked URL, it redirects the user and notifies their freezer.

A freezer is someone the profile owner has invited to take control of a profile. Once a profile has a freezer, the owner can't edit it directly — they send a request (edit, unlock, or lock-set), and the freezer accepts or denies it.

The backend is a Spring Boot REST API backed by PostgreSQL. The extension is a Firefox WebExtension (manifest v2) that talks to the backend at `localhost:8080`.

Stack: Java 25, Spring Boot 3.5, PostgreSQL, Flyway, Spring Security (OIDC), Spring HATEOAS, Thymeleaf + HTMX.
