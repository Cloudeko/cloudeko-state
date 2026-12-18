package dev.cloudeko.state.driver;

import java.util.List;

/**
 * A page of the entries under a prefix.
 *
 * @param entries the entries, in the order of their keys
 * @param hasMore whether entries follow the last one of the page
 */
public record Page(List<StoreEntry> entries, boolean hasMore) {
}
