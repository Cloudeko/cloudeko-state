open module dev.cloudeko.state.tests {

  requires dev.cloudeko.state;
  requires io.vertx.auth.common;
  requires io.vertx.grpc.client;
  requires io.vertx.grpc.server;
  requires java.logging;
  requires org.assertj.core;
  requires org.junit.jupiter.api;
  requires org.junit.jupiter.params;

  exports dev.cloudeko.state.tests;
  exports dev.cloudeko.state.tests.contract;
}
