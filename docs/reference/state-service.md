# State service

The service serves the gRPC service `cloudeko.state.v1.StateService`, defined in
[service.proto](../../proto/cloudeko/state/v1/service.proto), and the same calls as HTTP/JSON on the same socket.
Any program that can connect to the socket can call it.

## Calls

| Call            | HTTP                                  | What it does                                          |
| --------------- | ------------------------------------- | ----------------------------------------------------- |
| `GetStatus`     | `GET /v1/status`                      | Returns the version, and the counts of connections and backends |
| `Connect`       | `POST /v1/connections`                | Connects to a store and returns `token`, `store` and `expire_time` |
| `Disconnect`    | `POST /v1/connections:disconnect`     | Ends the token's connection, and returns `{}`         |
| `GetEntry`      | `GET /v1/entries/{key}`               | Returns the entry of a key                            |
| `SetEntry`      | `PUT /v1/entries/{key}`               | Writes the value of a key, and returns the entry      |
| `DeleteEntry`   | `DELETE /v1/entries/{key}`            | Deletes the entry of a key, and returns `deleted`     |
| `ListEntries`   | `GET /v1/entries?prefix=...`          | Returns a page of the entries under a prefix, sorted by their keys' UTF-8 bytes |
| `DeleteEntries` | `POST /v1/entries:delete`             | Deletes the entries under a prefix, and returns how many |

Every call but `Connect` carries the token of a connection in the header
`Authorization: Bearer <TOKEN>`, with the scheme in any case. The service checks the token before it reads the
request, and the call runs as the connection that the token names.

## Fields

| Field                       | Call                         | What it is                                                   |
| --------------------------- | ---------------------------- | ------------------------------------------------------------ |
| `store`                     | `Connect`                    | 1 to 63 lower-case letters, digits and `-`, starting with a letter |
| `memory`, `redis`, `sql`    | `Connect`                    | The driver. Set exactly one                                  |
| `redis.url`, `sql.url`      | `Connect`                    | The URL of the backend, without a username or a password     |
| `redis.username`, `sql.username` | `Connect`               | The user of the backend. A SQL server URL needs one, SQLite takes none |
| `redis.password`, `sql.password` | `Connect`               | The password of the user                                     |
| `idle_timeout`              | `Connect`                    | How long the connection lives without a call: 10 s to 24 h, 15 min when it is not set |
| `key`                       | `GetEntry`, `SetEntry`, `DeleteEntry` | 1 to 1024 bytes of non-empty segments split by `/`   |
| `value`                     | `SetEntry`                   | A JSON value of at most 1 MiB                                |
| `ttl`                       | `SetEntry`                   | How long the entry lives: longer than 0 and at most 365 days. Without it, the entry lives until it is deleted |
| `condition.absent`          | `SetEntry`                   | Writes only when the key has no entry                        |
| `condition.etag`            | `SetEntry`, `DeleteEntry`    | Writes or deletes only when the entry has this etag. It must not be empty, not even as `?condition.etag=` in an HTTP/JSON `DELETE` |
| `prefix`                    | `ListEntries`, `DeleteEntries` | Empty for every entry, or non-empty segments each followed by `/` |
| `page_size`                 | `ListEntries`                | 1 to 1000 entries. `0` means 100                             |
| `page_token`                | `ListEntries`                | The previous page's `next_page_token`, with the same prefix. It is that page's last key as base64url, and is not secret |

## Errors

The service checks the token first: a call with a missing or ended token fails with `UNAUTHENTICATED` whatever its
request holds. Over HTTP/JSON it answers `401` with the JSON body `{"code": 16, "message": "<MESSAGE>"}`. Every other
error answers over HTTP/JSON with the HTTP status of its gRPC status and the message in the header `grpc-message`. An
HTTP/JSON `DELETE` whose query sets an empty `condition.etag` fails with `INVALID_ARGUMENT` after the token check:
`400` with the JSON body `{"code": 3, "message": "Field 'condition.etag' must not be empty."}`.

| Status              | Message                                                          | When                                     |
| ------------------- | ---------------------------------------------------------------- | ---------------------------------------- |
| `UNAUTHENTICATED`   | `The call has no 'Authorization: Bearer' token: connect first.`  | The call has no token                    |
| `UNAUTHENTICATED`   | `The token is not a live connection: connect again.`             | The connection ended, or never was       |
| `INVALID_ARGUMENT`  | `Field '<FIELD>' ...`                                            | A field is missing or not valid. The message names the field |
| `INVALID_ARGUMENT`  | `The service has no driver '<DRIVER>'.`                          | `Connect` sets a driver that the service was built without |
| `INVALID_ARGUMENT`  | `Field 'sql.url' has scheme '<SCHEME>', which is not one of ...` | The `sql` URL of `Connect` has a scheme of no database the service knows. The message lists the schemes |
| `UNAVAILABLE`       | `Database '<URL>' cannot be used.`                               | `Connect` cannot use the SQL database    |
| `PERMISSION_DENIED` | `Database '<URL>' refused the credentials of user '<USER>'.`     | The SQL database refuses the username or the password |
| `UNAVAILABLE`       | `Redis server '<URL>' cannot be used.`                           | `Connect` cannot use the Redis server    |
| `PERMISSION_DENIED` | `Redis server '<URL>' refused the credentials of user '<USER>'.` | The Redis server refuses the username or the password. A Redis URL without a user names the user `default` |
| `NOT_FOUND`         | `Key '<KEY>' has no entry.`                                      | `GetEntry` of a key without entry        |
| `ABORTED`           | `The condition on key '<KEY>' does not hold.`                    | The condition of `SetEntry` or `DeleteEntry` does not hold |
| `INTERNAL`          | `The backend failed.`                                            | The backend failed during a call. The cause goes only to the log of the service |

An error never contains a password, nor the text of a backend's own error: that goes only to the log of the
service, at `WARNING`.

## Limits

| Limit                        | Value                    |
| ---------------------------- | ------------------------ |
| Store name                   | 1 to 63 characters       |
| Key                          | 1 to 1024 bytes          |
| Value                        | 1 MiB of JSON            |
| Request                      | 2 MiB                    |
| Page                         | 1000 entries             |
| Idle timeout                 | 10 s to 24 h             |
| Time to live                 | 365 days                 |
| Connections of a SQL backend | 8                        |
| Path of the socket, on Linux | At most 106 bytes        |
