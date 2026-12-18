package dev.cloudeko.state;

import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.impl.StateServiceImpl;
import io.vertx.core.Deployable;
import java.util.List;

/**
 * The state service: entries of JSON values by key, in stores in memory, in Redis or in a SQL database, served as
 * {@code cloudeko.state.v1.StateService} on a Unix domain socket, over gRPC and over HTTP/JSON.
 *
 * <h2><a id="connections">Connections</a></h2>
 *
 * <p>
 * A caller connects to one store with {@code Connect}, which names the driver of the store and the URL and the
 * credentials of its backend, and gets a token. Every other call carries the token as {@code Authorization: Bearer
 * <TOKEN>}. Connections to the same backend share it: one Redis client, or one pool of at most 8 SQL connections. The
 * service keeps the credentials only in memory, while a connection uses them, and never answers, logs or writes a
 * password. A connection ends after its idle timeout without a call, and a call with an ended token fails with
 * {@code UNAUTHENTICATED}.
 *
 * <h2><a id="lifecycle">Deploying and undeploying</a></h2>
 *
 * <p>
 * Deploying the service runs these steps in order, and stops at the first that fails:
 * <ol>
 * <li>It creates the data folder when it is missing.</li>
 * <li>It deletes a file at the path of the socket, such as the socket of a run that crashed, and opens the
 * socket.</li>
 * </ol>
 * Undeploying it closes the socket, ends every connection and closes every backend. The data folder holds only the
 * files of {@code sqlite:} stores: the service writes nothing else.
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
   * Creates the state service. The service copies the options, so later changes to them do not reach it. Deploying
   * it fails with:
   * <ul>
   * <li>{@link io.vertx.core.file.FileSystemException} naming the data folder when it cannot be created, such as when
   * it is a file</li>
   * <li>{@link java.net.SocketException} naming the socket when its folder is missing, when its path has more than
   * 106 bytes on Linux, or when it cannot be opened</li>
   * </ul>
   *
   * @param options the data folder and the socket of the service
   * @param drivers the drivers, each with a name of its own
   * @return the state service, not deployed yet
   * @throws IllegalArgumentException when the options have no data folder or no socket, or two drivers have one name
   */
  static StateService create(StateServiceOptions options, List<Driver> drivers) {
    return new StateServiceImpl(options, drivers);
  }
}
