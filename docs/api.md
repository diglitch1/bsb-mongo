# API

Base path: `/api`

Swagger UI is at `/swagger-ui.html` when the app is running. All responses use Spring HATEOAS, so each payload includes a `_links` object.

## Users

`POST /api/users` — create a user

`GET /api/users/{id}` — get by id

`GET /api/users/by-username/{username}` — get by username

`GET /api/users/search/{term}` — search by username (paged)

`PUT /api/users/{id}` — replace user

`PATCH /api/users/{id}` — partial update

`DELETE /api/users/{id}` — delete user

## Profiles

`POST /api/profiles` — create a profile

`GET /api/profiles` — list profiles for a user (pass `userId` in request body)

`GET /api/profiles/{id}` — get a single profile

## Requests

No REST controller yet. Request handling (create edit request, approve, deny) is implemented in `RequestService` but not exposed as endpoints.
