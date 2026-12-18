# Call the service with curl

The service answers HTTP/JSON on the same socket as gRPC. Each call has a path, and its fields are JSON. Every call
sends `Content-Type: application/json`, a `GET` too: without it the service answers `415`.

1. Connect to a store, and keep the token:

   ```sh
   socket=/var/lib/cloudeko/state/state.sock
   token=$(curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X POST http://localhost/v1/connections \
     -d '{"store": "orders", "redis": {"url": "redis://localhost:6379/0", "password": "'"$REDIS_PASSWORD"'"}}' \
     | jq -r .token)
   ```

2. Write an entry that lives for one hour, only when the key has no entry yet:

   ```sh
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X PUT http://localhost/v1/entries/anne/7 \
     -H "Authorization: Bearer $token" \
     -d '{"value": {"cart": [42]}, "condition": {"absent": {}}, "ttl": "3600s"}'
   ```

   The answer is the entry, with its `etag`.

3. Change it, only when nobody else wrote it since:

   ```sh
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X PUT http://localhost/v1/entries/anne/7 \
     -H "Authorization: Bearer $token" -d '{"value": {"cart": [42, 43]}, "condition": {"etag": "<ETAG>"}}'
   ```

4. Read it, list the entries under a prefix, and delete them:

   ```sh
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" http://localhost/v1/entries/anne/7 -H "Authorization: Bearer $token"
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" "http://localhost/v1/entries?prefix=anne/&page_size=10" \
     -H "Authorization: Bearer $token"
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X POST http://localhost/v1/entries:delete \
     -H "Authorization: Bearer $token" -d '{"prefix": "anne/"}'
   ```

   A list answer with a `nextPageToken` has more entries. Send it as `page_token`, with the same prefix, to read
   the next page.

5. End the connection:

   ```sh
   curl -s --unix-socket "$socket" -H "Content-Type: application/json" -X POST http://localhost/v1/connections:disconnect \
     -H "Authorization: Bearer $token" -d '{}'
   ```

A call that fails answers with the HTTP status of its gRPC status, such as `404` for `NOT_FOUND`, and the message in
the header `grpc-message`, percent-encoded. A call without a live token answers `401` with a JSON body of the gRPC
code and the message, such as `{"code": 16, "message": "The token is not a live connection: connect again."}`.
