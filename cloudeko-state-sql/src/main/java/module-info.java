module dev.cloudeko.state.sql {

  requires transitive dev.cloudeko.state;
  requires dev.cloudeko.data;
  requires dev.cloudeko.data.postgres;
  requires dev.cloudeko.data.mariadb;
  requires dev.cloudeko.data.sqlserver;
  requires dev.cloudeko.data.sqlite;
  requires dev.cloudeko.data.protobuf;
  requires dev.cloudeko.schema.protobuf;
  requires com.google.protobuf;
  requires io.vertx.grpc.server;
  requires io.vertx.sql.client;
  requires io.vertx.sql.client.pg;
  requires io.vertx.sql.client.mysql;
  requires io.vertx.sql.client.mssql;
  requires io.vertx.sql.client.jdbc;
  requires org.xerial.sqlitejdbc;

  exports dev.cloudeko.state.sql;
  exports dev.cloudeko.state.sql.v1 to com.google.protobuf, dev.cloudeko.data.protobuf;
}
