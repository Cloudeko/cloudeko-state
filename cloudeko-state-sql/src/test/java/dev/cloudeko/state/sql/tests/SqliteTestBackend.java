package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StoreDriver;
import dev.cloudeko.state.tests.contract.TestBackend;
import java.util.List;

final class SqliteTestBackend implements TestBackend {

  static final String URL = "sqlite:state.db";

  @Override
  public StateService createService(StateServiceOptions options) {
    return StateService.create(options, List.of(new dev.cloudeko.state.sql.SqlDriver()));
  }

  @Override
  public ConnectRequest.Builder connectRequest(String password) {
    SqlDriver.Builder sql = SqlDriver.newBuilder().setUrl(URL);
    if (password != null) {
      sql.setPassword(password);
    }
    return ConnectRequest.newBuilder().setSql(sql);
  }

  @Override
  public ConnectOptions connectOptions() {
    return new ConnectOptions().setDriver(StoreDriver.SQL).setUrl(URL);
  }

  @Override
  public String password() {
    return null;
  }
}
