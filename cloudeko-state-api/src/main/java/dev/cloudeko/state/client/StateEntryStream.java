package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.Fluent;
import io.vertx.codegen.annotations.VertxGen;
import io.vertx.core.Handler;
import io.vertx.core.streams.ReadStream;

/**
 * A prefix's entries in key order, read one page at a time as the stream asks for more. A page that fails ends the
 * stream through its exception handler.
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
