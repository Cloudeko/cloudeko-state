package dev.cloudeko.state.dist;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.memory.MemoryDriver;
import dev.cloudeko.state.redis.RedisDriver;
import dev.cloudeko.state.sql.SqlDriver;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.Vertx;
import java.util.List;
import java.util.concurrent.CompletionException;
import sun.misc.Signal;

/**
 * The command {@code cloudeko-state <DATA_DIR> <SOCKET>}. It deploys the {@link StateService} with every driver, its
 * data folder at {@code <DATA_DIR>} and its socket at {@code <SOCKET>}, and undeploys it on {@code SIGINT} or
 * {@code SIGTERM}. It prints why the service cannot start to the standard error stream. It exits with one of these
 * codes:
 * <ul>
 * <li>0 when the service stopped after a signal</li>
 * <li>1 when the service cannot start</li>
 * <li>2 when the arguments are not two paths</li>
 * <li>128 plus the number of the signal when a second signal comes while the service stops</li>
 * </ul>
 */
public final class Main {

  private static final int FAILURE_EXIT_CODE = 1;
  private static final int USAGE_EXIT_CODE = 2;
  private static final int SIGNAL_EXIT_CODE_BASE = 128;

  private final StateServiceOptions options;

  Main(StateServiceOptions options) {
    this.options = options;
  }

  public static void main(String[] args) {
    if (args.length != 2 || args[0].isEmpty() || args[1].isEmpty()) {
      System.err.println("Usage: cloudeko-state <DATA_DIR> <SOCKET>");
      System.exit(USAGE_EXIT_CODE);
    }
    System.exit(new Main(new StateServiceOptions().setDataDirectory(args[0]).setSocket(args[1])).serve());
  }

  /**
   * Runs the state service until a stop signal.
   *
   * @return the exit code
   */
  int serve() {
    Promise<Void> stopSignal = Promise.promise();
    catchSignal(new Signal("INT"), stopSignal);
    catchSignal(new Signal("TERM"), stopSignal);
    Vertx vertx = Vertx.vertx();
    List<Driver> drivers = List.of(new MemoryDriver(), new RedisDriver(), new SqlDriver());
    Future<String> deployment = vertx.deployVerticle(StateService.create(options, drivers));
    Future<String> stop = deployment.compose(deploymentId -> stopSignal.future().map(deploymentId));
    Future<Void> lifetime = stop.compose(vertx::undeploy);
    try {
      lifetime.toCompletionStage().toCompletableFuture().join();
      return 0;
    } catch (CompletionException failure) {
      System.err.println(failure.getCause().getMessage());
      return FAILURE_EXIT_CODE;
    } finally {
      vertx.close().toCompletionStage().toCompletableFuture().join();
    }
  }

  private void catchSignal(Signal signal, Promise<Void> stopSignal) {
    Signal.handle(signal, _ -> stopOrHalt(signal, stopSignal));
  }

  /**
   * Stops the service at the first signal, and halts at the second, when the service does not stop.
   */
  private void stopOrHalt(Signal signal, Promise<Void> stopSignal) {
    if (!stopSignal.tryComplete()) {
      Runtime.getRuntime().halt(SIGNAL_EXIT_CODE_BASE + signal.getNumber());
    }
  }
}
