package dev.cloudeko.state.impl;

import com.google.protobuf.Descriptors.FieldDescriptor;
import com.google.protobuf.Descriptors.ServiceDescriptor;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcService;
import dev.cloudeko.state.connection.impl.BackendReferenceImpl;
import dev.cloudeko.state.connection.internal.BackendReference;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Driver;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.ext.auth.User;
import io.vertx.ext.auth.authentication.AuthenticationProvider;
import io.vertx.ext.auth.authentication.CredentialValidationException;
import io.vertx.ext.auth.authentication.Credentials;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.common.ServiceMethod;
import io.vertx.grpc.common.ServiceName;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.Service;
import io.vertx.grpc.server.StatusException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gRPC service {@code cloudeko.state.v1.StateService}, and the {@link AuthenticationProvider} of its calls: a token
 * authenticates as the live connection it names. Every method runs on the deployment's context. It closes when the
 * service stops, and again when the gRPC server closes.
 */
final class StateGrpcService implements Service, AuthenticationProvider {

  private static final String NO_LIVE_CONNECTION = "The token is not a live connection: connect again.";
  private static final String DRIVER_NOT_SET = "Field 'driver' is missing: set one of 'memory', 'redis' or 'sql'.";

  private final Context context;
  private final Path dataDirectory;
  private final Map<String, Driver> drivers;
  private final Map<BackendSpecification, BackendReference> backends = new HashMap<>();

  StateGrpcService(Context context, Path dataDirectory, Map<String, Driver> drivers) {
    this.context = context;
    this.dataDirectory = dataDirectory;
    this.drivers = drivers;
  }

  @Override
  public ServiceName name() {
    return StateServiceGrpcService.SERVICE_NAME;
  }

  @Override
  public ServiceDescriptor descriptor() {
    return StateServiceGrpcService.SERVICE_DESCRIPTOR;
  }

  @Override
  public List<ServiceMethod<?, ?>> methods() {
    return StateServiceGrpcService.all();
  }

  @Override
  @SuppressWarnings("unchecked")
  public <Request, Response> Handler<GrpcServerRequest<Request, Response>> handler(
      ServiceMethod<Request, Response> method) {
    Handler<?> handler = switch (method.methodName()) {
      case "GetStatus" -> new GetStatusHandler(this);
      case "Connect" -> new ConnectHandler(this);
      case "Disconnect" -> new DisconnectHandler();
      case "GetEntry" -> new GetEntryHandler();
      case "SetEntry" -> new SetEntryHandler();
      case "DeleteEntry" -> new DeleteEntryHandler();
      case "ListEntries" -> new ListEntriesHandler();
      case "DeleteEntries" -> new DeleteEntriesHandler();
      default -> throw new IllegalArgumentException("The service has no method '" + method.methodName() + "'.");
    };
    return (Handler<GrpcServerRequest<Request, Response>>) handler;
  }

  @Override
  public Future<User> authenticate(Credentials credentials) {
    if (credentials instanceof TokenCredentials tokenCredentials) {
      for (BackendReference backend : backends.values()) {
        Connection connection = backend.findConnection(tokenCredentials.getToken());
        if (connection != null) {
          return Future.succeededFuture(connection);
        }
      }
    }
    return Future.failedFuture(new CredentialValidationException(NO_LIVE_CONNECTION));
  }

  int getConnectionCount() {
    return backends.values().stream().mapToInt(BackendReference::getConnectionCount).sum();
  }

  int getBackendCount() {
    return backends.size();
  }

  /**
   * Connects to a store on the backend that the request's driver reads. Equal specifications share one backend.
   *
   * @param request the request
   * @param store the store's name
   * @param idleTimeout how long the connection lives without a call
   * @return the connection, or the driver's {@link StatusException} when the backend cannot open
   * @throws StatusException with {@code INVALID_ARGUMENT} when the request sets no driver, a driver that the service
   * lacks, or fields that the driver refuses
   */
  Future<Connection> connect(ConnectRequest request, String store, Duration idleTimeout) {
    FieldDescriptor field = ConnectRequest.getDescriptor().findFieldByNumber(request.getDriverCase().getNumber());
    if (field == null) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, DRIVER_NOT_SET);
    }
    Driver driver = drivers.get(field.getName());
    if (driver == null) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "The service has no driver '" + field.getName() + "'.");
    }
    BackendSpecification specification;
    try {
      specification = driver.readSpecification(request, dataDirectory);
    } catch (IllegalArgumentException failure) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, failure.getMessage());
    }
    BackendReference backend = backends.computeIfAbsent(specification, _ -> {
      BackendReference reference = new BackendReferenceImpl(context, specification);
      return reference.closeHandler(_ -> backends.remove(specification, reference));
    });
    return backend.connect(store, idleTimeout);
  }

  @Override
  public Future<Void> close() {
    List<BackendReference> closing = List.copyOf(backends.values());
    backends.clear();
    return Future.join(closing.stream().map(BackendReference::close).toList()).mapEmpty();
  }
}
