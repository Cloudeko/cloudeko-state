# Connections, stores and drivers

A program keeps its state in a store: a set of entries, each a JSON value under a key. The service holds no values
of its own. It passes each call on to the backend that holds the store.

## Stores and entries

A store has a name of 1 to 63 characters: a lower-case letter, then lower-case letters, digits and `-`. A backend
holds many stores, and the stores never see each other's entries.

An entry has these parts:

| Part          | What it is                                                                       |
| ------------- | -------------------------------------------------------------------------------- |
| `key`         | 1 to 1024 bytes of segments split by `/`, such as `orders/anne/7`. No segment is empty |
| `value`       | A JSON value of at most 1 MiB: an object, an array, a string, a number, `true`, `false` or `null` |
| `etag`        | A text that changes each time the entry is written                               |
| `expire_time` | When the entry expires, when it was written with a `ttl`                         |

An entry that has expired is gone: no call returns it, and the backend deletes it later.

## Conditions

A write can carry a condition. When the condition does not hold, the call fails with `ABORTED` and changes nothing:

- `absent` holds when the key has no entry. Use it to create an entry only once.
- `etag` holds when the entry of the key has that etag. Use it to change an entry that you read, only when nobody
  else wrote it since.

When two programs write the same key with the same etag at the same time, exactly one of them succeeds.

## Connections

A program connects to one store on one backend, and gets the token of the connection. Every other call carries the
token in its `Authorization: Bearer` header. A token is 32 random bytes in base64url.

A connection ends when the program disconnects, when the service stops, or when no call has used it for its idle
timeout: 15 minutes by default, 10 seconds to 24 hours when the program sets it. A call with a token that has
ended fails with `UNAUTHENTICATED`. The program then connects again.

## Drivers and backends

A driver connects to a kind of backend:

| Driver   | Backend                                         | URL                                       |
| -------- | ----------------------------------------------- | ----------------------------------------- |
| `memory` | The memory of the service. Its entries are gone when the service stops | None                 |
| `redis`  | Redis                                           | `redis://host:6379/0` or `rediss://...`   |
| `sql`    | PostgreSQL                                      | `postgresql://host:5432/database`         |
| `sql`    | MariaDB                                         | `mariadb://host:3306/database`            |
| `sql`    | SQL Server                                      | `sqlserver://host:1433`                   |
| `sql`    | SQLite, in a file inside the data folder        | `sqlite:state.db`                         |

A URL never holds a username or a password: they are fields of their own, and the service never writes a password
to a log line or an error.

Connections with the same driver, URL, username and password share one backend, with one pool of connections to
the database: at most 8 for a SQL database. The service closes a backend when its last connection ends.

The first connection to a SQL database creates the table of entries, `entries`, and the table of its
version, `cloudeko_state_schema`. The user needs the right to create tables the first time.

In Redis, an entry is the hash `<STORE>:<KEY>`, and the sorted set `<STORE>` lists the store's keys.

## Related

- [State service](../reference/state-service.md)
- [Call the service from Java](../how-to/call-the-service-from-java.md)
