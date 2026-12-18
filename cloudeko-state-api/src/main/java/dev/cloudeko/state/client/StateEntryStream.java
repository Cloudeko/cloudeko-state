package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.Fluent;
import io.vertx.codegen.annotations.VertxGen;
import io.vertx.core.Handler;
import io.vertx.core.streams.ReadStream;

/**
 * The entries under a prefix, in the order of their keys, read one page at a time as the stream is asked for more. A
 * page that fails ends the stream with its failure, through the exception handler.
 */
@VertxGen
public interface StateEntryStream extends ReadStream<StateEntry> {

  @Fluent
  @Override
  StateEntryStream handler(Handler<StateEntry> handler);

  @Fluent
  @Override
  StateEntryStream exceptionHandler(Handler<Throwable> handler);

  @Fluent
  @Override
  StateEntryStream endHandler(Handler<Void> handler);

  @Fluent
  @Override
  StateEntryStream pause();

  @Fluent
  @Override
  StateEntryStream resume();

  @Fluent
  @Override
  StateEntryStream fetch(long amount);
}
