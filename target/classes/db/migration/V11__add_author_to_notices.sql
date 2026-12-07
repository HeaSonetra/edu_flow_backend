ALTER TABLE notices ADD COLUMN author_id UUID REFERENCES users(id);
