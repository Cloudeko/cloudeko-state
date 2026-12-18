CREATE TABLE "entries" ("store" TEXT NOT NULL, "key" BLOB NOT NULL, "value" TEXT NOT NULL, "revision" INTEGER NOT NULL, "expire_time" TEXT, CONSTRAINT "pk_entries" PRIMARY KEY ("store", "key"));

CREATE INDEX "ix_entries_expire_time" ON "entries" ("expire_time");
