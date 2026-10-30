-- Links may now never expire: a NULL expiry_date means no expiry
ALTER TABLE links ALTER COLUMN expiry_date DROP NOT NULL;
