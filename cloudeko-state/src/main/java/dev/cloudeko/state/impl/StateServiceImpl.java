package dev.cloudeko.state.impl;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.driver.Driver;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.file.FileSystem;
import io.vertx.core.file.FileSystemException;
import io.vertx.core.http.HttpServer;
import io.vertx.core.net.SocketAddress;
import io.vertx.grpc.server.GrpcServer;
import io.vertx.grpc.server.GrpcServerOptions;
import java.net.SocketException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@link StateService} on a Vert.x gRPC server, with HTTP/JSON transcoding, on a Unix domain socket. The calls go
 * through an {@link AuthenticationHandler} to a {@link StateGrpcService}.
 */
public final class StateServiceImpl implements StateService {

  private static final System.Logger LOGGER = System.getLogger(StateServiceImpl.class.getName());

  /**
   * The most bytes of a request: a value of 1 MiB as JSON, with its key and its fields.
   */
  private static final long MAX_REQUEST_SIZE = 2L * 1024 * 1024;

  private final Path dataDirectory;
  private final Path socket;
  private final Map<String, Driver> drivers = new HashMap<>();
  private StateGrpcService service;
  private HttpServer httpServer;

  public StateServiceImpl(StateServiceOptions options, List<Driver> drivers) {
    if (options.getDataDirectory() == null) {
      throw new IllegalArgumentException("Field 'dataDirectory' is missing.");
    }
    if (options.getSocket() == null) {
      throw new IllegalArgumentException("Field 'socket' is missing.");
    }
    this.dataDirectory = Path.of(options.getDataDirectory()).toAbsolutePath().normalize();
    this.socket = Path.of(options.getSocket());
    for (Driver driver : drivers) {
      if (this.drivers.putIfAbsent(driver.getName(), driver) != null) {
        throw new IllegalArgumentException("Driver '" + driver.getName() + "' is given twice.");
      }
    }
  }

  @Override
  public Future<?> deploy(Context context) {
    service = new StateGrpcService(context, dataDirectory, Map.copyOf(drivers));
    FileSystem fileSystem = context.owner().fileSystem();
    return createDataDirectory(fileSystem)
        .compose(_ -> deleteSocket(fileSystem))
        .compose(_ -> listen(context))
        .onSuccess(_ -> LOGGER.log(System.Logger.Level.INFO, () -> "The state service listens on '" + socket + "'."));
  }

  @Override
  public Future<?> undeploy(Context context) {
    Future<Void> httpServerClose = httpServer == null ? Future.succeededFuture() : httpServer.close();
    return httpServerClose.eventually(service::close);
  }

  private Future<Void> createDataDirectory(FileSystem fileSystem) {
    return fileSystem.mkdirs(dataDirectory.toString()).recover(this::failDataDirectory);
  }

  private Future<Void> failDataDirectory(Throwable failure) {
    String message = "Data folder '" + dataDirectory + "' cannot be created: " + failure.getMessage();
    return Future.failedFuture(new FileSystemException(message, failure));
  }

  private Future<Void> deleteSocket(FileSystem fileSystem) {
    String path = socket.toString();
    return fileSystem.exists(path).compose(exists -> exists ? fileSystem.delete(path) : Future.succeededFuture());
  }

  private Future<HttpServer> listen(Context context) {
    GrpcServerOptions options = new GrpcServerOptions().setMaxMessageSize(MAX_REQUEST_SIZE);
    GrpcServer grpcServer = GrpcServer.server(context.owner(), options);
    grpcServer.addService(service);
    AuthenticationHandler authentication = new AuthenticationHandler(service, grpcServer);
    SocketAddress address = SocketAddress.domainSocketAddress(socket.toString());
    Future<HttpServer> listening = context.owner().createHttpServer().requestHandler(authentication).listen(address);
    return listening.onSuccess(server -> httpServer = server).recover(this::failSocket);
  }

  private Future<HttpServer> failSocket(Throwable failure) {
    String message = "Socket '" + socket + "' cannot be opened: " + failure.getMessage();
    return Future.failedFuture(new SocketException(message, failure));
  }
}
