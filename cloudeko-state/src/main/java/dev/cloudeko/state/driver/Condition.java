package dev.cloudeko.state.driver;

/**
 * The condition of a write or a delete, on its key's live entry. An expired entry counts as none.
 */
public sealed interface Condition {

  /**
   * Returns whether the condition holds.
   *
   * @param entry the key's live entry, or {@code null} when it has none
   * @return {@code true} when the write or the delete may run
   */
  boolean holds(StoreEntry entry);

  /**
   * No condition: the write or the delete always runs.
   */
  record None() implements Condition {

    @Override
    public boolean holds(StoreEntry entry) {
      return true;
    }
  }

  /**
   * The key has no live entry.
   */
  record Absent() implements Condition {

    @Override
    public boolean holds(StoreEntry entry) {
      return entry == null;
    }
  }

  /**
   * The key's live entry has an etag.
   *
   * @param etag the etag
   */
  record Matches(String etag) implements Condition {

    @Override
    public boolean holds(StoreEntry entry) {
      return entry != null && entry.etag().equals(etag);
    }
  }
}
