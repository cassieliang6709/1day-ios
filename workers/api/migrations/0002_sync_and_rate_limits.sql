ALTER TABLE comments ADD COLUMN updated_at INTEGER;
UPDATE comments SET updated_at = created_at WHERE updated_at IS NULL;

ALTER TABLE reactions ADD COLUMN updated_at INTEGER;
UPDATE reactions SET updated_at = created_at WHERE updated_at IS NULL;

CREATE INDEX IF NOT EXISTS members_room_updated ON members (room_code, updated_at);
CREATE INDEX IF NOT EXISTS clips_room_updated ON clips (room_code, updated_at);
CREATE INDEX IF NOT EXISTS comments_room_updated ON comments (room_code, updated_at);
CREATE INDEX IF NOT EXISTS reactions_room_updated ON reactions (room_code, updated_at);

CREATE TABLE IF NOT EXISTS room_deletions (
  room_code  TEXT NOT NULL,
  kind       TEXT NOT NULL,
  record_id  TEXT NOT NULL,
  deleted_at INTEGER NOT NULL,
  PRIMARY KEY (room_code, kind, record_id)
);
CREATE INDEX IF NOT EXISTS room_deletions_room ON room_deletions (room_code, deleted_at);

CREATE TABLE IF NOT EXISTS rate_limits (
  bucket_key TEXT PRIMARY KEY,
  count      INTEGER NOT NULL,
  expires_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS rate_limits_expires ON rate_limits (expires_at);
