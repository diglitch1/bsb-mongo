# MongoDB vs. PostgreSQL (DBI project)

BSB stores its data in PostgreSQL through JPA (the relational branch). This project adds a
second storage branch, MongoDB, with an **embedded** document model, and compares both.

## Why embedded fits BSB

The Firefox extension loads all blocking rules of a user on every page load. Relational, that
is a join over 4 tables (`users`, `profile`, `profile_matches`, `request`). Embedded, it is one
document read by username. BSB reads far more often than it writes, which is the textbook case
for embedding.

## Relational model (unchanged, Flyway + JPA)

| Table | Content | Keys |
|---|---|---|
| `users` | id, username | PK id, username unique |
| `profile` | redirect | FK `user_id` (owner), FK `freezer_id` -> users (1:n) |
| `profile_matches` | match_type, pattern | FK `profile_id` -> profile (1:n) |
| `request` | dtype, reason, decision, ... | FK `sender_id`, `receiver_id` -> users, FK `set_id` -> profile: the Kreuztabelle (users m:n profile) |

## Embedded model (collection `users`, one document per user)

Code: `src/main/java/.../persistance/mongo/`

```json
{
  "_id": 1,
  "username": "user0",
  "profiles": [
    {
      "profileId": 1,
      "redirect": "https://example.org/focus",
      "freezer": { "userId": 17, "username": "user16" },
      "matches": [ { "type": "BlackList", "pattern": ".*youtube\\.com.*" } ],
      "requests": [
        {
          "requestId": 1, "type": "Edit",
          "sender":   { "userId": 1,  "username": "user0" },
          "receiver": { "userId": 17, "username": "user16" },
          "reason": "need it for school", "decision": null,
          "newState": { "type": "WhiteList", "pattern": ".*github\\.com.*" }
        }
      ]
    }
  ]
}
```

### What changed compared to the tables

| Relational | Embedded | Why |
|---|---|---|
| table `profile` + FK `user_id` | array `profiles` inside the user | a profile always belongs to exactly one user |
| table `profile_matches` + FK | array `matches` inside the profile | pure 1:n child, only ever read with its profile |
| table `request` + FKs | array `requests` inside the profile | read together with the profile it is about |
| FKs `freezer_id`, `sender_id`, `receiver_id` | `{userId, username}` copy (`UserRef`) | frontend can show names without a 2nd query |
| `dtype` + many nullable columns (single-table inheritance) | field `type`, only the fields that type needs | documents don't need a fixed column set |
| FK constraints enforced by the DB | no referential integrity | the application is responsible |

Trade-off: usernames are copied. Renaming a user means updating every document that references
them. Usernames practically never change in BSB, so this is acceptable.

| Class | Replaces |
|---|---|
| `UserDocument` (`@Document("users")`) | `users` |
| `ProfileEmb` | `profile` |
| `MatchEmb` | `profile_matches` |
| `RequestEmb` | `request` |
| `UserRef` | the user foreign keys |

## Seeder

Code: `src/main/java/.../seed/`

- `SeedGenerator.generate(n)` builds n users in memory. Fixed random seed (42): the same n
  always gives the same data.
- Shape per user: 2 profiles, 3 match rules each. About half the profiles have a freezer and an
  Edit request; about a quarter of the others have a LockSet invitation.
- `Seeder.writeSql(data)` writes through JPA (users, then profiles + rules, then requests),
  with JDBC batching (`hibernate.jdbc.batch_size=500`) and `flush()` + `clear()` every 500
  rows so 100k users stay fast and memory stays flat.
- `Seeder.writeMongo(data)` builds one `UserDocument` per user and inserts them with
  `insertMany` in chunks of 1,000.
- `Seeder.reset()` empties both (`TRUNCATE ... CASCADE`, drop collection).
- `Seeder.seed(n)` = generate + both writes.

For the benchmark (time only the writes, not the generation):

```java
seeder.reset();
var data = SeedGenerator.generate(n);
// start timer
seeder.writeSql(data);
// stop timer, start timer
seeder.writeMongo(data);
// stop timer
```

Test: `SeederTest` checks that both databases contain the same number of users, profiles,
rules, frozen profiles and requests.

## Running it

Requirements: Docker, JDK 25 (not newer: Lombok breaks on 27).

```sh
docker compose up -d db mongo     # Postgres on localhost:5433, Mongo on localhost:27017
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
./mvnw test                       # tests start their own containers (Testcontainers)
```

Postgres uses host port **5433** so it doesn't clash with a locally installed PostgreSQL.
The Mongo connection is `MONGO_URI` (default `mongodb://localhost:27017/bsb`); for the cloud
run only this variable changes.

Look at the data:

```sh
docker compose exec mongo mongosh bsb --eval 'db.users.findOne()'
docker compose exec db psql -U bsb -d bsb -c 'select count(*) from users'
```
