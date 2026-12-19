package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.tests.HttpStateClient.JsonResponse;
import io.vertx.core.file.FileSystemException;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonObject;
import java.io.IOException;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StateServiceTest extends HttpServiceTest {

  @Nested
  class Deploy {

    @Test
    void createsTheDataFolder() throws TimeoutException {
      deploy();

      assertThat(Path.of(options.getDataDirectory())).isDirectory().isEmptyDirectory();
    }

    @Test
    void replacesAFileAtThePathOfTheSocket() throws TimeoutException, IOException {
      Files.writeString(Path.of(options.getSocket()), "left over");

      deploy();

      JsonResponse response = http.send(HttpMethod.POST, "/v1/connections:disconnect", null, new JsonObject());
      assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void failsWhenTheFolderOfTheSocketIsMissing() {
      options.setSocket(folder.resolve("missing/state.sock").toString());

      Throwable failure = catchThrowable(StateServiceTest.this::deploy);

      assertThat(failure).isInstanceOf(SocketException.class).hasMessageContaining("'" + options.getSocket() + "'");
    }

    @Test
    void failsWhenTheDataFolderIsAFile() throws IOException {
      Files.writeString(folder.resolve("file"), "not a folder");
      options.setDataDirectory(folder.resolve("file").toString());

      Throwable failure = catchThrowable(StateServiceTest.this::deploy);

      assertThat(failure).isInstanceOf(FileSystemException.class).hasMessageContaining("Data folder");
    }

    @Test
    void refusesOptionsWithoutASocket() {
      StateServiceOptions withoutSocket = new StateServiceOptions().setDataDirectory(folder.toString());

      Throwable failure = catchThrowable(() -> StateService.create(withoutSocket, List.of()));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'socket' is missing.");
    }

    @Test
    void refusesOptionsWithoutADataFolder() {
      StateServiceOptions withoutDataDirectory = new StateServiceOptions().setSocket(options.getSocket());

      Throwable failure = catchThrowable(() -> StateService.create(withoutDataDirectory, List.of()));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'dataDirectory' is missing.");
    }

    @Test
    void refusesTwoDriversWithOneName() {
      Throwable failure = catchThrowable(() -> StateService.create(options, List.of(new TestDriver(), new TestDriver())));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Driver 'sql' is given twice.");
    }

    @Test
    void refusesAConnectionToADriverThatTheServiceLacks() throws TimeoutException {
      deploy();
      JsonObject body = new JsonObject().put("store", "orders").put("memory", new JsonObject());

      JsonResponse response = http.send(HttpMethod.POST, "/v1/connections", null, body);

      assertThat(response.statusCode()).isEqualTo(400);
      assertThat(response.grpcMessage()).isEqualTo("The service has no driver 'memory'.");
    }
  }

  @Nested
  class Undeploy {

    @Test
    void closesTheSocket() throws TimeoutException {
      String deploymentId = deploy();

      vertx.undeploy(deploymentId).await(TIMEOUT);

      assertThatThrownBy(() -> http.send(HttpMethod.GET, "/v1/entries", null, null));
    }
  }
}
