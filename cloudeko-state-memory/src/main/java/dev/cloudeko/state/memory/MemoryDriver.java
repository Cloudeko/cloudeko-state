package dev.cloudeko.state.memory;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.memory.impl.MemorySpecification;
import java.nio.file.Path;

/**
 * The driver of the {@code memory} stores: entries in the memory of the service, which are fast and gone when the
 * service stops. The driver has one backend, which it creates on the first connection and keeps: its entries outlive
 * the connections, so a caller that connects again finds them.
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
