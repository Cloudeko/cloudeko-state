module dev.cloudeko.state {

  requires transitive dev.cloudeko.state.api;
  requires io.vertx.grpc.server;
  requires io.vertx.grpc.transcoding;
  requires io.vertx.auth.common;
  requires static io.vertx.codegen.api;
  requires static io.vertx.codegen.json;

  exports dev.cloudeko.state;
  exports dev.cloudeko.state.driver to dev.cloudeko.state.memory, dev.cloudeko.state.redis, dev.cloudeko.state.sql,
      dev.cloudeko.state.dist, dev.cloudeko.state.tests;
  exports dev.cloudeko.state.connection.internal to dev.cloudeko.state.tests;
  exports dev.cloudeko.state.connection.impl to dev.cloudeko.state.tests;

  provides io.vertx.core.spi.VertxServiceProvider with dev.cloudeko.state.impl.UserLocal;
}
