-- One row per phone per day it was opened. The ID is random and made on the phone; nothing personal is stored.
CREATE TABLE IF NOT EXISTS pings (
  id   TEXT NOT NULL,
  day  TEXT NOT NULL,   -- YYYY-MM-DD, Nairobi time
  plan TEXT NOT NULL,   -- trial | free | paid
  v    TEXT,            -- app version
  PRIMARY KEY (id, day)
);
CREATE INDEX IF NOT EXISTS pings_day ON pings(day);
