package dev.cloudeko.state.memory;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.memory.impl.MemorySpecification;
import java.nio.file.Path;

/**
 * The {@code memory} driver: entries in the service's memory, gone when it stops. Its one backend outlives the
 * connections, so a caller that connects again finds its entries.
 */
public final class MemoryDriver implements Driver {

  private final MemorySpecification specification = new MemorySpecification();

  @Override
  public String getName() {
    return "memory";
  }

  @Override
  public BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory) {
    return specification;
  }
}
