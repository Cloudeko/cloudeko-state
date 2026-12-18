module dev.cloudeko.state.redis {

  requires dev.cloudeko.state;
  requires io.vertx.grpc.server;
  requires io.vertx.redis.client;

  exports dev.cloudeko.state.redis;
}
