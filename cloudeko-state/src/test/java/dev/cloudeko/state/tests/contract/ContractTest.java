package dev.cloudeko.state.tests.contract;

import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.tests.VertxTest;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

public abstract class ContractTest extends VertxTest {

  @TempDir
  protected Path folder;

  protected StateServiceOptions options;

  private String deploymentId;

  protected abstract TestBackend testBackend();

  @BeforeEach
  void deployService() throws TimeoutException {
    String dataDirectory = folder.resolve("data").toString();
    options = new StateServiceOptions().setDataDirectory(dataDirectory).setSocket(folder.resolve("state.sock").toString());
    deploymentId = vertx.deployVerticle(testBackend().createService(options)).await(TIMEOUT);
  }

  @AfterEach
  void undeployService() throws TimeoutException {
    vertx.undeploy(deploymentId).await(TIMEOUT);
  }

  protected void restart() throws TimeoutException {
    vertx.undeploy(deploymentId).await(TIMEOUT);
    deploymentId = vertx.deployVerticle(testBackend().createService(options)).await(TIMEOUT);
  }

  protected String newStoreName() {
    return "s" + UUID.randomUUID().toString().replace("-", "");
  }
}
