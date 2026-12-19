package dev.cloudeko.state.impl;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.driver.Driver;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.file.FileSystem;
import io.vertx.core.file.FileSystemException;
import io.vertx.core.http.HttpServer;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.net.SocketAddress;
import io.vertx.grpc.server.GrpcServer;
import io.vertx.grpc.server.GrpcServerOptions;
import java.lang.System.Logger.Level;
import java.net.SocketException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StateServiceImpl implements StateService {

  private static final System.Logger LOGGER = System.getLogger(StateServiceImpl.class.getName());
  private static final long MAX_REQUEST_BYTES = 2L * 1024 * 1024;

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
    GrpcServerOptions grpcOptions = new GrpcServerOptions().setMaxMessageSize(MAX_REQUEST_BYTES);
    GrpcServer grpcServer = GrpcServer.server(context.owner(), grpcOptions).addService(service);
    Handler<HttpServerRequest> handler = new AuthenticationHandler(service, new ConditionQueryHandler(grpcServer));
    httpServer = context.owner().createHttpServer().requestHandler(handler);
    FileSystem fileSystem = context.owner().fileSystem();
    String socketPath = socket.toString();
    Future<Void> dataFolder = fileSystem.mkdirs(dataDirectory.toString()).recover(failure -> {
      String message = "Data folder '" + dataDirectory + "' cannot be created: " + failure.getMessage();
      return Future.failedFuture(new FileSystemException(message, failure));
    });
    Future<Boolean> socketFile = dataFolder.compose(_ -> fileSystem.exists(socketPath));
    Future<Void> staleSocket = socketFile.compose(hasSocketFile -> hasSocketFile
        ? fileSystem.delete(socketPath)
        : Future.succeededFuture());
    Future<HttpServer> listening = staleSocket.compose(_ -> listen());
    return listening.onSuccess(_ -> LOGGER.log(Level.INFO, () -> "The state service listens on '" + socket + "'."));
  }

  @Override
  public Future<?> undeploy(Context context) {
    return httpServer.close().eventually(service::close);
  }

  private Future<HttpServer> listen() {
    Future<HttpServer> server = httpServer.listen(SocketAddress.domainSocketAddress(socket.toString()));
    return server.recover(failure -> {
      String message = "Socket '" + socket + "' cannot be opened: " + failure.getMessage();
      return Future.failedFuture(new SocketException(message, failure));
    });
  }
}
