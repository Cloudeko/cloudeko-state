module dev.cloudeko.state.api {

  requires transitive com.google.protobuf;
  requires transitive io.vertx.core;
  requires transitive io.vertx.grpc.common;
  requires io.vertx.auth.common;
  requires com.google.protobuf.util;
  requires io.vertx.grpc.client;
  requires proto.google.common.protos;
  requires static io.vertx.grpc.server;
  requires static io.vertx.grpc.transcoding;
  requires static io.vertx.codegen.api;
  requires static io.vertx.codegen.json;

  exports dev.cloudeko.state.api.v1;
  exports dev.cloudeko.state.client;
}
