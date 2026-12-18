CREATE TABLE `entries` (`store` VARCHAR(63) NOT NULL COMMENT 'The name of the store.', `key` VARBINARY(1024) NOT NULL COMMENT 'The key, in UTF-8, so that keys sort by their bytes on every database.', `value` LONGTEXT NOT NULL COMMENT 'The value, as JSON text.', `revision` BIGINT NOT NULL COMMENT 'The revision of the entry, which every write increments. The etag of the entry is the revision as text.', `expire_time` DATETIME(6) NULL COMMENT 'When the entry expires. Unset when it does not expire.', CONSTRAINT `pk_entries` PRIMARY KEY (`store`, `key`));

CREATE INDEX `ix_entries_expire_time` ON `entries` (`expire_time`);

ALTER TABLE `entries` COMMENT = 'A row of the table `entries`: one entry of one store. The stores of a database share the table.';
