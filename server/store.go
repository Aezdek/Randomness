package main

import (
	"context"
	"database/sql"
	"encoding/json"
	"fmt"

	_ "modernc.org/sqlite"
)

// Entity is one synced record. The version with the highest (UpdatedAt, Origin) wins.
type Entity struct {
	Kind      string          `json:"kind"`
	ID        string          `json:"id"`
	Data      json.RawMessage `json:"data"`
	UpdatedAt int64           `json:"updatedAt"`
	Origin    string          `json:"origin"`
	Deleted   bool            `json:"deleted"`
}

func (e Entity) supersedes(updatedAt int64, origin string) bool {
	return e.UpdatedAt > updatedAt || (e.UpdatedAt == updatedAt && e.Origin > origin)
}

// Store keeps the latest version of every record plus a log position (rev) for each,
// so a client can ask for "everything after rev N".
type Store struct{ db *sql.DB }

func OpenStore(path string) (*Store, error) {
	db, err := sql.Open("sqlite", "file:"+path+"?_pragma=journal_mode(WAL)&_pragma=busy_timeout(5000)&_pragma=synchronous(NORMAL)")
	if err != nil {
		return nil, err
	}
	db.SetMaxOpenConns(1) // one writer; sync requests are tiny
	_, err = db.Exec(`
		CREATE TABLE IF NOT EXISTS entities (
			kind TEXT NOT NULL,
			id TEXT NOT NULL,
			data TEXT NOT NULL,
			updated_at INTEGER NOT NULL,
			origin TEXT NOT NULL,
			deleted INTEGER NOT NULL DEFAULT 0,
			rev INTEGER NOT NULL,
			PRIMARY KEY (kind, id)
		);
		CREATE INDEX IF NOT EXISTS entities_rev ON entities(rev);
		CREATE TABLE IF NOT EXISTS meta (k TEXT PRIMARY KEY, v INTEGER NOT NULL);
		INSERT OR IGNORE INTO meta (k, v) VALUES ('rev', 0);`)
	if err != nil {
		return nil, fmt.Errorf("migrate: %w", err)
	}
	return &Store{db: db}, nil
}

func (s *Store) Close() error { return s.db.Close() }

// Apply writes every change that is newer than what is stored, then returns up to limit records
// whose rev is after since. When more is true, call again with since = the returned rev.
func (s *Store) Apply(ctx context.Context, changes []Entity, since int64, limit int) (rev int64, out []Entity, more bool, err error) {
	tx, err := s.db.BeginTx(ctx, nil)
	if err != nil {
		return 0, nil, false, err
	}
	defer tx.Rollback()

	if err = tx.QueryRowContext(ctx, `SELECT v FROM meta WHERE k = 'rev'`).Scan(&rev); err != nil {
		return 0, nil, false, err
	}
	for _, e := range changes {
		var curAt int64
		var curOrigin string
		qerr := tx.QueryRowContext(ctx, `SELECT updated_at, origin FROM entities WHERE kind = ? AND id = ?`, e.Kind, e.ID).Scan(&curAt, &curOrigin)
		if qerr != nil && qerr != sql.ErrNoRows {
			return 0, nil, false, qerr
		}
		if qerr == nil && !e.supersedes(curAt, curOrigin) {
			continue // already have this version or a newer one (a retried request lands here)
		}
		rev++
		_, err = tx.ExecContext(ctx, `
			INSERT INTO entities (kind, id, data, updated_at, origin, deleted, rev) VALUES (?, ?, ?, ?, ?, ?, ?)
			ON CONFLICT (kind, id) DO UPDATE SET data = excluded.data, updated_at = excluded.updated_at,
				origin = excluded.origin, deleted = excluded.deleted, rev = excluded.rev`,
			e.Kind, e.ID, string(e.Data), e.UpdatedAt, e.Origin, e.Deleted, rev)
		if err != nil {
			return 0, nil, false, err
		}
	}
	if _, err = tx.ExecContext(ctx, `UPDATE meta SET v = ? WHERE k = 'rev'`, rev); err != nil {
		return 0, nil, false, err
	}

	rows, err := tx.QueryContext(ctx, `
		SELECT kind, id, data, updated_at, origin, deleted, rev FROM entities
		WHERE rev > ? ORDER BY rev LIMIT ?`, since, limit+1)
	if err != nil {
		return 0, nil, false, err
	}
	out = []Entity{}
	var lastRev int64
	for rows.Next() {
		var e Entity
		var data string
		var r int64
		if err = rows.Scan(&e.Kind, &e.ID, &data, &e.UpdatedAt, &e.Origin, &e.Deleted, &r); err != nil {
			rows.Close()
			return 0, nil, false, err
		}
		if len(out) == limit {
			more = true
			break
		}
		e.Data = json.RawMessage(data)
		out = append(out, e)
		lastRev = r
	}
	rows.Close()
	if err = tx.Commit(); err != nil {
		return 0, nil, false, err
	}
	if more {
		rev = lastRev
	}
	return rev, out, more, nil
}
