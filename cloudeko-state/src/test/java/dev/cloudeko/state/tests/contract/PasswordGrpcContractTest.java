package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Value;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class PasswordGrpcContractTest extends GrpcContractTest {

  private final String wrongPassword = "made-up-" + UUID.randomUUID();
  private final List<String> logLines = new CopyOnWriteArrayList<>();
  private final Handler logHandler = new Handler() {

    private final SimpleFormatter formatter = new SimpleFormatter();

    @Override
    public void publish(LogRecord line) {
      logLines.add(formatter.format(line));
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
    }
  };

  @BeforeEach
  void recordLogLines() {
    logHandler.setLevel(Level.ALL);
    Logger.getLogger("").addHandler(logHandler);
  }

  @AfterEach
  void stopRecordingLogLines() {
    Logger.getLogger("").removeHandler(logHandler);
  }

  @Test
  void neverReturnsOrLogsAPassword() throws TimeoutException {
    String token = connect();
    Value value = Value.newBuilder().setStringValue("cart").build();
    ConnectRequest.Builder wrongConnect = testBackend().connectRequest(wrongPassword);
    send(StateServiceGrpcClient.SetEntry, SetEntryRequest.newBuilder().setKey("anne/7").setValue(value).build(), token);
    send(StateServiceGrpcClient.GetEntry, GetEntryRequest.newBuilder().setKey("anne/7").build(), token);
    send(StateServiceGrpcClient.ListEntries, ListEntriesRequest.getDefaultInstance(), token);
    send(StateServiceGrpcClient.DeleteEntry, DeleteEntryRequest.newBuilder().setKey("anne/7").build(), token);
    fail(StateServiceGrpcClient.Connect, wrongConnect.setStore(newStoreName()).build(), null);
    fail(StateServiceGrpcClient.Connect, wrongConnect.setStore("Not A Store").build(), null);
    status(token);

    restart();

    List<String> passwords = Stream.of(testBackend().password(), wrongPassword).filter(Objects::nonNull).toList();
    assertThat(responses).hasSizeGreaterThanOrEqualTo(7);
    for (String password : passwords) {
      assertThat(responses).noneMatch(response -> response.contains(password));
      assertThat(logLines).noneMatch(line -> line.contains(password));
    }
  }
}
