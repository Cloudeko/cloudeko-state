# Call the service from Java

A Java program calls the service through `StateClient`, a Vert.x client. It connects to the store, keeps the token,
and connects again when the service has ended the connection.

1. Import the Vert.x BOM `io.vertx:vertx-dependencies` 5.2.1 or later, which sets the version of
   `vertx-grpc-client`, and add the dependencies:

   <!-- x-release-please-released-start-version -->
   ```xml
   <dependency>
     <groupId>dev.cloudeko</groupId>
     <artifactId>cloudeko-state-api</artifactId>
     <version>0.1.1</version>
   </dependency>
   <dependency>
     <groupId>io.vertx</groupId>
     <artifactId>vertx-grpc-client</artifactId>
   </dependency>
   ```
   <!-- x-release-please-released-end -->

2. In a named module, require the API:

   ```java
   requires dev.cloudeko.state.api;
   ```

3. Create the client on the socket of the service, connect to a store, and write, change and read an entry:

   ```java
   import dev.cloudeko.state.client.ConnectOptions;
   import dev.cloudeko.state.client.SetOptions;
   import dev.cloudeko.state.client.StateClient;
   import dev.cloudeko.state.client.StateClientOptions;
   import dev.cloudeko.state.client.StoreDriver;
   import io.vertx.core.Vertx;
   import io.vertx.core.json.JsonObject;

   Vertx vertx = Vertx.vertx();
   StateClient client = StateClient.create(vertx,
       new StateClientOptions().setSocket("/var/lib/cloudeko/state/state.sock"));

   client.connect("orders", new ConnectOptions().setDriver(StoreDriver.SQL)
       .setUrl("postgresql://db.example.com:5432/orders").setUsername("orders").setPassword(password))
       .compose(store -> store.set("anne/7", new JsonObject().put("cart", 42))
           .compose(entry -> store.set("anne/7", new JsonObject().put("cart", 43),
               new SetOptions().setEtag(entry.getEtag())))
           .compose(_ -> store.get("anne/7")))
       .onSuccess(entry -> System.out.println(entry.getValue()));
   ```

`get` returns `null` when the key has no entry. A write with a condition that does not hold fails with
`StateException`, whose `getStatus()` returns `ABORTED`. Every other failure of the service is a `StateException`
with the status that [State service](../reference/state-service.md#errors) lists.

To read the entries under a prefix, read the stream of `list`. It reads one page at a time, as fast as its handler
takes them:

```java
store.list("anne/").handler(entry -> System.out.println(entry.getKey()))
    .endHandler(done -> System.out.println("All entries read."));
```

Close the store to end its connection, and the client to end all of them:

```java
client.close();
```
