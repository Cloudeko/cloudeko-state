CREATE TABLE "entries" ("store" varchar(63) NOT NULL, "key" bytea NOT NULL, "value" text NOT NULL, "etag" varchar(22) NOT NULL, "expire_time" timestamptz, CONSTRAINT "pk_entries" PRIMARY KEY ("store", "key"));

CREATE INDEX "ix_entries_expire_time" ON "entries" ("expire_time");

COMMENT ON TABLE "entries" IS 'A row of the table `entries`: one entry of one store. The stores of a database share the table.';

COMMENT ON COLUMN "entries"."store" IS 'The name of the store.';

COMMENT ON COLUMN "entries"."key" IS 'The key, in UTF-8, so that keys sort by their bytes on every database.';

COMMENT ON COLUMN "entries"."value" IS 'The value, as JSON text.';

COMMENT ON COLUMN "entries"."etag" IS 'The etag of the entry''s last write: 16 random bytes in base64url.';

COMMENT ON COLUMN "entries"."expire_time" IS 'When the entry expires. Unset when it does not expire.';
