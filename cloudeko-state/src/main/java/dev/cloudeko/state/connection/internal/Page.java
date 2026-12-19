package dev.cloudeko.state.connection.internal;

import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.driver.StoreEntry;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

public record Page(List<StoreEntry> entries, boolean hasMore) {

  /**
   * Returns the page as {@code ListEntries} returns it. When entries follow, the next page's token is the page's last
   * key in base64url.
   *
   * @return the response
   * @throws IllegalStateException when a value is not JSON
   */
  public ListEntriesResponse toProtobuf() {
    ListEntriesResponse.Builder response = ListEntriesResponse.newBuilder();
    entries.forEach(entry -> response.addEntries(entry.toProtobuf()));
    if (hasMore && !entries.isEmpty()) {
      byte[] lastKey = entries.getLast().key().getBytes(StandardCharsets.UTF_8);
      response.setNextPageToken(Base64.getUrlEncoder().withoutPadding().encodeToString(lastKey));
    }
    return response.build();
  }
}
