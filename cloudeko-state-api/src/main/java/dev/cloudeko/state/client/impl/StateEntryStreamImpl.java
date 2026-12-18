package dev.cloudeko.state.client.impl;

import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.client.StateEntry;
import dev.cloudeko.state.client.StateEntryStream;
import io.vertx.core.AsyncResult;
import io.vertx.core.Context;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A {@link StateEntryStream} that reads one page at a time. Its state belongs to the context it was made on: a call
 * from another thread runs on that context. It reads the next page only when its entries are all delivered and there
 * is demand.
 */
final class StateEntryStreamImpl implements StateEntryStream {

  private final Context context;
  private final StateStoreImpl store;
  private final String prefix;
  private final Deque<StateEntry> entries = new ArrayDeque<>();
  private Handler<StateEntry> handler;
  private Handler<Throwable> exceptionHandler;
  private Handler<Void> endHandler;
  private long demand = Long.MAX_VALUE;
  private String pageToken = "";
  private boolean isReading;
  private boolean isLastPage;
  private boolean isDone;

  StateEntryStreamImpl(Context context, StateStoreImpl store, String prefix) {
    this.context = context;
    this.store = store;
    this.prefix = prefix;
  }

  @Override
  public StateEntryStream handler(Handler<StateEntry> handler) {
    onContext(() -> deliverTo(handler));
    return this;
  }

  @Override
  public StateEntryStream exceptionHandler(Handler<Throwable> handler) {
    onContext(() -> exceptionHandler = handler);
    return this;
  }

  @Override
  public StateEntryStream endHandler(Handler<Void> handler) {
    onContext(() -> endHandler = handler);
    return this;
  }

  @Override
  public StateEntryStream pause() {
    onContext(() -> demand = 0);
    return this;
  }

  @Override
  public StateEntryStream resume() {
    return fetch(Long.MAX_VALUE);
  }

  @Override
  public StateEntryStream fetch(long amount) {
    if (amount < 0) {
      throw new IllegalArgumentException("Argument 'amount' must not be negative, not " + amount + ".");
    }
    onContext(() -> addDemand(amount));
    return this;
  }

  private void onContext(Runnable action) {
    if (Vertx.currentContext() == context) {
      action.run();
    } else {
      context.runOnContext(_ -> action.run());
    }
  }

  private void deliverTo(Handler<StateEntry> handler) {
    this.handler = handler;
    deliver();
  }

  private void addDemand(long amount) {
    demand = Long.MAX_VALUE - demand < amount ? Long.MAX_VALUE : demand + amount;
    deliver();
  }

  private void deliver() {
    while (handler != null && demand > 0 && !entries.isEmpty()) {
      if (demand != Long.MAX_VALUE) {
        demand--;
      }
      handler.handle(entries.poll());
    }
    if (handler == null || isReading || isDone || !entries.isEmpty()) {
      return;
    }
    if (isLastPage) {
      isDone = true;
      if (endHandler != null) {
        endHandler.handle(null);
      }
    } else if (demand > 0) {
      isReading = true;
      store.listPage(prefix, pageToken).onComplete(page -> onContext(() -> receive(page)));
    }
  }

  private void receive(AsyncResult<ListEntriesResponse> page) {
    isReading = false;
    if (page.failed()) {
      fail(page.cause());
      return;
    }
    try {
      page.result().getEntriesList().forEach(entry -> entries.add(store.toStateEntry(entry)));
    } catch (IllegalStateException failure) {
      fail(failure);
      return;
    }
    pageToken = page.result().getNextPageToken();
    isLastPage = pageToken.isEmpty();
    deliver();
  }

  private void fail(Throwable failure) {
    isDone = true;
    entries.clear();
    if (exceptionHandler != null) {
      exceptionHandler.handle(failure);
    }
  }
}
