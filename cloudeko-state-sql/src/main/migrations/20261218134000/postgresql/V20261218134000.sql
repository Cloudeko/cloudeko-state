CREATE TABLE "entries" ("store" varchar(63) NOT NULL, "key" bytea NOT NULL, "value" text NOT NULL, "revision" bigint NOT NULL, "expire_time" timestamptz, CONSTRAINT "pk_entries" PRIMARY KEY ("store", "key"));

CREATE INDEX "ix_entries_expire_time" ON "entries" ("expire_time");

COMMENT ON TABLE "entries" IS 'A row of the table `entries`: one entry of one store. The stores of a database share the table.';

COMMENT ON COLUMN "entries"."store" IS 'The name of the store.';

COMMENT ON COLUMN "entries"."key" IS 'The key, in UTF-8, so that keys sort by their bytes on every database.';

COMMENT ON COLUMN "entries"."value" IS 'The value, as JSON text.';

COMMENT ON COLUMN "entries"."revision" IS 'The revision of the entry, which every write increments. The etag of the entry is the revision as text.';

COMMENT ON COLUMN "entries"."expire_time" IS 'When the entry expires. Unset when it does not expire.';
