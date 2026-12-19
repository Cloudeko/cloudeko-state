package dev.cloudeko.state;

import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.impl.StateServiceImpl;
import io.vertx.core.Deployable;
import java.util.List;

/**
 * The state service: JSON values by key, in stores in memory, in Redis or in a SQL database. It serves
 * {@code cloudeko.state.v1.StateService} on a Unix domain socket, over gRPC and HTTP/JSON.
 *
 * <h2><a id="connections">Connections</a></h2>
 *
 * <p>
 * A caller connects to one store with {@code Connect}, which names the store's driver and its backend's URL and
 * credentials, and gets a token. Every other call carries the token as {@code Authorization: Bearer <TOKEN>}.
 * Connections to one backend share it: one Redis client, or one pool of at most 8 SQL connections. The service keeps
 * credentials only in memory while a connection uses them, and never returns, logs or writes a password. A connection
 * ends after its idle timeout without a call. A call with an ended token fails with {@code UNAUTHENTICATED}.
 *
 * <h2><a id="lifecycle">Deploying and undeploying</a></h2>
 *
 * <p>
 * Deploying the service runs these steps in order, and stops at the first that fails:
 * <ol>
 * <li>It creates the data folder when it is missing.</li>
 * <li>It deletes any file at the socket's path, such as the socket of a run that crashed, and opens the socket.</li>
 * </ol>
 * Undeploying it closes the socket, ends every connection and closes every backend. The data folder holds only the
 * files of {@code sqlite:} stores.
 *
 * <p>
 * Calls run at the same time, and no call waits for another.
 *
 * @apiNote The command {@code cloudeko-state} deploys the service with every driver, and undeploys it on
 * {@code SIGTERM}:
 *
 * <pre>{@code
 * vertx.deployVerticle(StateService.create(new StateServiceOptions().setDataDirectory("/var/lib/cloudeko/state")
 *     .setSocket("/var/lib/cloudeko/state/state.sock"), List.of(new MemoryDriver(), new RedisDriver())));
 * }</pre>
 */
public interface StateService extends Deployable {

  /**
   * Creates the service. It copies the options, so later changes do not reach it. Deploying it fails with:
   * <ul>
   * <li>{@link io.vertx.core.file.FileSystemException} naming the data folder when it cannot be created, such as when
   * it is a file</li>
   * <li>{@link java.net.SocketException} naming the socket when its folder is missing, its path has more than 106 bytes
   * on Linux, or it cannot be opened</li>
   * </ul>
   *
   * @param options the service's data folder and socket
   * @param drivers the drivers, each with its own name
   * @return the service, not deployed yet
   * @throws IllegalArgumentException when the options have no data folder or no socket, or two drivers share a name
   */
  static StateService create(StateServiceOptions options, List<Driver> drivers) {
    return new StateServiceImpl(options, drivers);
  }
}
