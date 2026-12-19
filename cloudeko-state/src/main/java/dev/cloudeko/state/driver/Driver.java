package dev.cloudeko.state.driver;

import dev.cloudeko.state.api.v1.ConnectRequest;
import java.nio.file.Path;

/**
 * Reads a {@code Connect}'s backend from the request's {@code driver} field. The service picks the driver whose name is
 * the field that the request sets.
 */
public interface Driver {

  /**
   * Returns the driver's name, which is the {@code driver} field that it reads: {@code memory}, {@code redis} or
   * {@code sql}.
   *
   * @return the name
   */
  String getName();

  /**
   * Reads and checks the driver's field in a request. It returns the backend's specification in normal form, so two
   * requests for one backend give equal specifications: the scheme and the host in lower case, the default port filled
   * in, and a file path made absolute in the data folder.
   *
   * @param request a request that sets the driver's field
   * @param dataDirectory the service's data folder, absolute
   * @return the specification
   * @throws IllegalArgumentException when a field is missing or wrong, with a message that names the field, such as
   * {@code sql.url}, and never holds the password
   */
  BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory);
}
