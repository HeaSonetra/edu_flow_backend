DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'users'::regclass
          AND contype = 'u'
          AND conkey = (SELECT array_agg(attnum) FROM pg_attribute WHERE attrelid = 'users'::regclass AND attname = 'username')
    LOOP
        EXECUTE 'ALTER TABLE users DROP CONSTRAINT ' || r.conname;
    END LOOP;
END $$;
