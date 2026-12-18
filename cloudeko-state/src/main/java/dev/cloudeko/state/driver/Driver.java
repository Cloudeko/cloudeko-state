package dev.cloudeko.state.driver;

import dev.cloudeko.state.api.v1.ConnectRequest;
import java.nio.file.Path;

/**
 * A driver: what reads the backend of a {@code Connect} from its field of {@code driver}: the memory of the service,
 * Redis, or SQL databases. The service gets its drivers from whoever creates it, and picks the driver of a
 * {@code Connect} by the name of the field that the request sets.
 */
public interface Driver {

  /**
   * Returns the name of the driver: the name of the field of the {@code driver} of a {@code ConnectRequest} that it
   * reads, {@code memory}, {@code redis} or {@code sql}.
   *
   * @return the name
   */
  String getName();

  /**
   * Reads the field of the driver in a request, checks it, and returns the specification of its backend in the one
   * form that names the backend, so that two requests for one backend give equal specifications: the scheme and the
   * host in lower case, the default port filled in, and a file path made absolute in the data folder.
   *
   * @param request a request that sets the field of the driver
   * @param dataDirectory the data folder of the service, absolute
   * @return the specification in its normal form
   * @throws IllegalArgumentException when a field of the driver is missing or wrong, with a message that names the
   * field, as {@code sql.url}, and never holds the password
   */
  BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory);
}
