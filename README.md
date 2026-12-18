# Cloudeko State

A state service: stores of JSON values by key, over gRPC and HTTP/JSON, on a Unix domain socket. A program connects
to a store, and the service keeps the values in memory, in Redis, or in a SQL database: PostgreSQL, MariaDB,
SQL Server or SQLite. A program writes the same calls whatever backend holds its store.

## Get started

Start the service with its data folder and the path of its socket:

```sh
cloudeko-state /var/lib/cloudeko/state /var/lib/cloudeko/state/state.sock
```

Connect to a store in memory, write a value and read it again:

```sh
socket=/var/lib/cloudeko/state/state.sock
token=$(curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X POST http://localhost/v1/connections \
  -d '{"store": "orders", "memory": {}}' | jq -r .token)
curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X PUT http://localhost/v1/entries/anne/7 \
  -H "Authorization: Bearer $token" -d '{"value": {"cart": [42]}}'
curl -s --unix-socket "$socket" -H "Content-Type: application/json" http://localhost/v1/entries/anne/7 -H "Authorization: Bearer $token"
```

The service serves `cloudeko.state.v1.StateService` on the socket:

| Call            | What it does                                                        |
| --------------- | ------------------------------------------------------------------- |
| `GetStatus`     | Returns the version of the service and its counts of connections and backends |
| `Connect`       | Connects to a store on a backend and returns the token of the connection |
| `Disconnect`    | Ends the connection of the token                                    |
| `GetEntry`      | Returns the entry of a key                                          |
| `SetEntry`      | Writes the value of a key, when its condition holds                 |
| `DeleteEntry`   | Deletes the entry of a key, when its condition holds                |
| `ListEntries`   | Lists the entries under a prefix, one page at a time                |
| `DeleteEntries` | Deletes the entries under a prefix                                  |

Every call but `Connect` sends the token of a connection in `Authorization: Bearer <TOKEN>`.

Each release has the native binary for Linux on x64 and arm64, Windows on x64 and macOS on arm64, as
`cloudeko-state-linux-x64.tar.gz`, `cloudeko-state-linux-arm64.tar.gz`, `cloudeko-state-windows-x64.zip` and
`cloudeko-state-macos-arm64.tar.gz`.

## Modules

| Module                         | What it has                                                                 |
| ------------------------------ | --------------------------------------------------------------------------- |
| `cloudeko-state-api`           | The protocol in [proto/](proto/), its Java messages and Vert.x gRPC stubs, and the Vert.x client `StateClient` |
| `cloudeko-state`               | The service, and the contract of a driver                                   |
| `cloudeko-state-memory`        | The driver of stores in memory                                              |
| `cloudeko-state-redis`         | The driver of stores in Redis                                               |
| `cloudeko-state-sql`          | The driver of stores in PostgreSQL, MariaDB, SQL Server and SQLite, with the table of entries and its migrations |
| `cloudeko-state-dist`          | The command and its native binary                                           |

## Documentation

- Concept: [Connections, stores and drivers](docs/concepts/connections-stores-and-drivers.md)
- How to: [Call the service from Java](docs/how-to/call-the-service-from-java.md)
- How to: [Call the service with curl](docs/how-to/call-the-service-with-curl.md)
- How to: [Build the native image](docs/how-to/build-the-native-image.md)
- Reference: [State service](docs/reference/state-service.md)
- Reference: [Command](docs/reference/command.md)

## Run the tests

Java 25 and Maven 3.9 or later. The tests of Redis, PostgreSQL, MariaDB and SQL Server run in Docker, and are
skipped when Docker is missing:

```sh
mvn verify
```

## License

[Apache License 2.0](LICENSE)
