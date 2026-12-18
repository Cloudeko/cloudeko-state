package dev.cloudeko.state.client;

import dev.cloudeko.state.client.impl.StateClientImpl;
import io.vertx.codegen.annotations.VertxGen;
import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * A client of the state service on its Unix domain socket. Each {@link #connect} makes a {@link StateStore}, a
 * connection to one store. A call fails with a {@link StateException} that has the status and the message of the
 * service. Any other failure, such as a service that does not run, is the one Vert.x gives.
 *
 * <p>
 * Every method may be called from any thread or Vert.x context.
 *
 * @apiNote A program connects to its stores once, and keeps them:
 *
 * <pre>{@code
 * StateClient client = StateClient.create(vertx,
 *     new StateClientOptions().setSocket("/var/lib/cloudeko/state/state.sock"));
 * StateStore sessions = client.connect("sessions", new ConnectOptions().setDriver(StoreDriver.MEMORY)).await();
 * sessions.set("anne/7", new JsonObject().put("cart", new JsonArray().add(42))).await();
 * StateEntry cart = sessions.get("anne/7").await();
 * client.close().await();
 * }</pre>
 *
 * @see StateStore
 */
@VertxGen
public interface StateClient {

  /**
   * Creates a client of the service on a socket. It connects to the socket on its first call. The client copies the
   * options, so later changes to them do not reach it.
   *
   * @param vertx the Vert.x instance
   * @param options the socket of the service
   * @return the client
   * @throws IllegalArgumentException when the socket is not set
   */
  static StateClient create(Vertx vertx, StateClientOptions options) {
    return new StateClientImpl(vertx, options);
  }

  /**
   * Connects to a store. The store keeps a copy of the options, password included, to connect again when its
   * connection ends. The call fails with:
   * <ul>
   * <li>{@link IllegalArgumentException} naming the field when the driver is not set, when the URL is missing for
   * {@link StoreDriver#REDIS} or {@link StoreDriver#SQL}, or when a URL or credentials are set for
   * {@link StoreDriver#MEMORY}</li>
   * <li>{@link StateException} with {@code INVALID_ARGUMENT} when the service rejects a field, naming it</li>
   * <li>{@link StateException} with {@code UNAVAILABLE} when the backend cannot be reached</li>
   * <li>{@link StateException} with {@code PERMISSION_DENIED} when the backend rejects the credentials</li>
   * </ul>
   *
   * @param store the name of the store: 1 to 63 lower-case letters, digits and {@code -}, starting with a letter
   * @param options the driver of the store, and the URL and the credentials of its backend
   * @return the store, or a failure as listed above
   */
  Future<StateStore> connect(String store, ConnectOptions options);

  /**
   * Disconnects every store of the client, and closes the client.
   *
   * @return done once every store is disconnected and the client is closed
   */
  Future<Void> close();
}
