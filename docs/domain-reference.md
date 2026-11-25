# BSB - Bullshit Blocker

Domain Reference

---

## What is this app?

**Bullshit Blocker** is a browser extension for content filtering. You create profiles named rulesets like "social-media-block" or "18+ block" that contain URL rules defining which sites are blocked or allowed.
You can have multiple profiles active at the same time.
If you want accountability, you can ask someone (e.g. a parent, a friend, an accountability partner) to take control of a profile. Once they accept, they become the **freezer** — the person who must approve any requests to unblock a site, edit a rule, or hand control back.
When you hit a blocked site, the extension redirects you somewhere else (e.g. example.com) and notifies your freezer.

---

## Entities

### `User`
The person using the app.

```
username  — display name, max 64 chars, must be unique
password  — authentication is handled via OpenID Connect, no password stored directly
```

A user can:
- own multiple profiles
- be the freezer of other people's profiles
- send and receive requests

---

### `Profile`
A named ruleset that controls what a user can visit in their browser. A user can have more than one profile active simultaneously.

```
user      — which user this profile belongs to
matches   — the list of URL rules (see Match below)
freezer   — the User currently in control of this profile (null = nobody in control)
redirect  — where to send the user when they hit a blocked site (e.g. "example.com")
```

> **Note on `notify`:** The original diagram has a `notify: List<User>` field on Profile.
> In practice this is not needed — the only person who ever gets notified when a blocked
> site is hit is the freezer. So notification goes directly to `profile.freezer`.
> The `notify` list has been dropped from the implementation.

**`freezer`** is either `null` (nobody in control) or a `User` (someone has taken control). If it's null, the profile owner can edit it freely. If it has a freezer, all changes go through that person first as requests.

**`redirect`** is a URL string. When the browser extension detects a blocked site, instead of just showing a blocked page, it sends the user here. Typically something productive like `example.com` or `duolingo.com`.

---

### `Match`
One URL rule inside a profile. Defines a single site pattern as either blocked or allowed.

```
pattern    — a regex pattern as a java.util.regex.Pattern, e.g. ".*\.tiktok\.com" or ".*\.khanacademy\.org"
matchType  — either BlackList (blocked) or WhiteList (allowed)
```

A `Match` lives inside a `Profile` — it has no table of its own, it's stored in a `profile_matches` table linked back to the profile.

> Patterns use **regex syntax** (`java.util.regex.Pattern`). `.*` means "any characters"
> and dots must be escaped with `\.` to match literally.

**Examples:**
| pattern | matchType |
|---|---|
| `.*\.tiktok\.com` | BlackList |
| `.*\.instagram\.com` | BlackList |
| `.*\.khanacademy\.org` | WhiteList |
| `.*\.youtube\.com` | BlackList |

---

### `MatchType` (enum)
Two options:
- `BlackList` — this URL pattern is **blocked**
- `WhiteList` — this URL pattern is **explicitly allowed**

> Stored in the database as `'B'` or `'W'` via `MatchTypeConverter`.

---

### `SetFreezer`
> **Note:** `SetFreezer` appears in the original PUML as a separate entity with a `user` field.
> In the actual implementation this was simplified — `Profile` just has a direct `freezer: User`
> field instead. `SetFreezer` as a standalone class is not used.
> When you see `SetFreezer` in the diagram, read it as: *"the User who is in control of this profile"*.

---

### `LogEntry`
A history record. Created whenever a blocked site is accessed, and whenever a request or response is made. Lets you look back and see what happened and when.

```
url        — the site that was visited or requested
timestamp  — when it happened
```

Both `Request` and `Response` lead to a `LogEntry` being created, so the full history of all requests and decisions is always recorded.

---

## Requests

A `Request` is sent from one user to another, asking for something to happen. All three request types share a common base.

### `Request` (base)
```
sender    — the user sending the request
receiver  — the user who needs to respond
reason    — optional message, e.g. "I need this for school"
```

> **Implementation note:** In code, the base `Request` also has a `profile` field (which
> profile this request is about) and a `decision` field (the response decision, stored
> directly on the request). These aren't in the PUML but were added for convenience.

Every request leads to a `LogEntry` being created.

---

### `LockSetRequest` — *"will you be my controller?"*

Sent when a user wants someone else to take control of one of their profiles. This is how the accountability system gets set up — you invite someone to be your freezer.

The PUML design defines its own fields for this:
```
requestee  — the person being asked to take control (e.g. the parent)
requested  — the person asking (e.g. the child/user)
set        — which profile they want the requestee to control
```

In practice these map to the base `Request` fields: `requestee` = `receiver`, `requested` = `sender`, `set` = `profile`. The code implementation just uses the inherited fields and adds nothing extra.

**What happens when accepted:**
The receiver becomes the `freezer` on that profile. From this point on, all `UnlockRequest` and `EditRequest` for that profile go to them.

**What happens when denied:**
Nothing changes. The profile stays without a freezer (or keeps its existing one).

**Validation before creating:**
- both users must exist
- the profile must exist
- the profile must belong to the sender (you can't hand over someone else's profile)
- the profile must not already have a freezer (`profile.freezer == null`)
- no duplicate pending request for the same profile should exist

---

### `UnlockRequest` — *"can I access this blocked site?"*

Sent when the browser extension detects that a user hit a blocked site and the user wants temporary or permanent access to it.

```
url  — the site they want unblocked
```

**What happens when accepted:**
The site is unblocked for the duration specified in `UnlockResponse.timeLimit`. If `timeLimit` is null, the unblock is permanent (the match gets removed from the profile).

**What happens when denied:**
Nothing changes. The site stays blocked.

**Validation before creating:**
- the url must actually be blocked by a match in the user's active profile
- a freezer must exist on the profile (otherwise the user can just edit it themselves)

---

### `EditRequest` — *"can I change this URL rule?"*

Sent when a user wants to add, edit, or delete a `Match` in their profile. Either the profile owner or the freezer can send this.

```
new_state  — what the match should look like after the edit
             (for a deletion, this would represent the match to remove)
```

**What happens when accepted:**
The match in the profile is updated to `new_state`.

**What happens when denied:**
The match stays as it is.

**Who can send it:**
Both the profile owner and the freezer can send an `EditRequest`. If there is no freezer, the owner can edit directly without going through a request.

---

## Responses

A `Response` is what the freezer (or the profile owner if no freezer exists) sends back after receiving a request.

### `Response` (base)
```
request   — which request this is responding to
decision  — either accept or deny
```

Every response leads to a `LogEntry` being created.

---

### `ResponseDecision` (enum)
- `accept` — approved, the requested change happens
- `deny` — rejected, nothing changes

---

### `UnlockResponse`
Response to an `UnlockRequest`.

```
timeLimit  — how long the site stays unblocked (optional)
             null = permanent unblock
             e.g. "2 hours", "1 day"
```

> **Implementation note:** In the PUML this is `TimeLimit: Option<TimeSpan>`. In code this
> field currently uses `jdk.jfr.Timespan` which is actually a JFR annotation, not a data type.
> This will need to be replaced with a proper type (e.g. `java.time.Duration`) when implemented.

---

### `LockSetResponse`
Response to a `LockSetRequest`. No extra fields — just accept or deny.

When accepted, the responder becomes the `freezer` on the profile.

---

### `EditResponse`
Response to an `EditRequest`. No extra fields — just accept or deny.

When accepted, the match in the profile is updated to the `new_state` from the request.

---

## Data Model

How the entities relate to each other:

```
User
 └── owns 1 or more Profiles
      └── each Profile has a list of Matches  (the URL rules)
      └── each Profile has a freezer          (the person in control, or null)
      └── each Profile has a redirect         (where to go when blocked)
```

## Runtime Flow

What happens at runtime when the extension is active:

```
Browser detects blocked site
  → user gets redirected to profile.redirect
  → freezer gets notified
  → LogEntry is created

User wants something changed
  → sends a Request (LockSet / Unlock / Edit)
  → LogEntry is created
  → freezer accepts or denies → Response
  → LogEntry is created
  → if accepted → the change is applied to the profile
```

---

## PUML vs Implementation

Things the code does differently from the original PUML diagram:

| In PUML                              | In code                                                                                                          |
|--------------------------------------|------------------------------------------------------------------------------------------------------------------|
| `Profile.frozen: Option<SetFreezer>` | `Profile.freezer: User` — simplified, no separate SetFreezer class                                               |
| `Profile.notify: List<User>`         | dropped — only the freezer gets notified, use `profile.freezer`                                                  |
| `SetFreezer` entity                  | not used — replaced by the `freezer` field directly on `Profile`                                                 |
| `Match.regex: WebsiteBlock`          | `Match.pattern: Pattern` — stored as `java.util.regex.Pattern`                                                   |
| `Profile.id`                         | uses `@EmbeddedId ProfileId` record — a wrapper around `Long` with `@JsonValue` for clean serialization          |
| `Request` base                       | code adds `profile` and `decision` fields not in the PUML                                                        |
| `LockSetRequest` fields              | `requestee`/`requested`/`set` from PUML are handled by inherited `sender`/`receiver`/`profile` from Request base |
| `UnlockResponse.TimeLimit`           | currently uses `jdk.jfr.Timespan` (annotation, not a data type) — needs to be fixed                             |
| `MatchType` enum values              | PUML: `blackList`/`whiteList`, Code: `BlackList`/`WhiteList` (PascalCase)                                        |

---

## Summary table

| Thing | Purpose |
|---|---|
| `User` | A person on the app |
| `Profile` | A named set of URL rules, e.g. "social-media-block" |
| `Match` | One URL rule inside a profile — blocked or allowed |
| `MatchType` | BlackList = blocked, WhiteList = allowed |
| `SetFreezer` | Not used in code — replaced by `Profile.freezer` (a User) |
| `Profile.freezer` | The User currently in control of a profile (null = no one) |
| `Profile.redirect` | Where the browser sends you when you hit a blocked site |
| `LogEntry` | A history record — what site, when, what happened |
| `Request` | Base type — a user asking another user for something |
| `LockSetRequest` | "will you take control of this profile for me?" |
| `UnlockRequest` | "can I access this blocked site?" |
| `EditRequest` | "can I add, edit or delete a URL rule?" |
| `Response` | Base type — accept or deny a request |
| `ResponseDecision` | accept = change happens, deny = nothing changes |
| `UnlockResponse` | accept/deny + optional time limit for how long the unblock lasts |
| `LockSetResponse` | accept/deny the request to become someone's controller |
| `EditResponse` | accept/deny the request to change a URL rule |
