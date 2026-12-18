CREATE TABLE [entries] ([store] NVARCHAR(63) NOT NULL, [key] VARBINARY(1024) NOT NULL, [value] NVARCHAR(MAX) NOT NULL, [revision] BIGINT NOT NULL, [expire_time] DATETIME2(6) NULL, CONSTRAINT [pk_entries] PRIMARY KEY NONCLUSTERED ([store], [key]));

CREATE INDEX [ix_entries_expire_time] ON [entries] ([expire_time]);

DECLARE @schema_schema_2 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'A row of the table `entries`: one entry of one store. The stores of a database share the table.', @level0type = N'SCHEMA', @level0name = @schema_schema_2, @level1type = N'TABLE', @level1name = N'entries';

DECLARE @schema_schema_3 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'The name of the store.', @level0type = N'SCHEMA', @level0name = @schema_schema_3, @level1type = N'TABLE', @level1name = N'entries', @level2type = N'COLUMN', @level2name = N'store';

DECLARE @schema_schema_4 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'The key, in UTF-8, so that keys sort by their bytes on every database.', @level0type = N'SCHEMA', @level0name = @schema_schema_4, @level1type = N'TABLE', @level1name = N'entries', @level2type = N'COLUMN', @level2name = N'key';

DECLARE @schema_schema_5 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'The value, as JSON text.', @level0type = N'SCHEMA', @level0name = @schema_schema_5, @level1type = N'TABLE', @level1name = N'entries', @level2type = N'COLUMN', @level2name = N'value';

DECLARE @schema_schema_6 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'The revision of the entry, which every write increments. The etag of the entry is the revision as text.', @level0type = N'SCHEMA', @level0name = @schema_schema_6, @level1type = N'TABLE', @level1name = N'entries', @level2type = N'COLUMN', @level2name = N'revision';

DECLARE @schema_schema_7 sysname = SCHEMA_NAME() EXEC sp_addextendedproperty @name = N'MS_Description', @value = N'When the entry expires. Unset when it does not expire.', @level0type = N'SCHEMA', @level0name = @schema_schema_7, @level1type = N'TABLE', @level1name = N'entries', @level2type = N'COLUMN', @level2name = N'expire_time';
