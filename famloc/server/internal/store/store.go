package store

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"sort"
	"sync"
	"time"
)

type Role string

const (
	RoleAdmin  Role = "admin"
	RoleMember Role = "member"
)

func (r Role) Valid() bool { return r == RoleAdmin || r == RoleMember }

type Device struct {
	ID        string    `json:"id"`
	Name      string    `json:"name"`
	Role      Role      `json:"role"`
	TokenHash string    `json:"tokenHash"`
	CreatedAt time.Time `json:"createdAt"`
}

var ErrNotFound = errors.New("device not found")

// Store keeps devices in a JSON file. Only token hashes are persisted, so a stolen
// data directory cannot be used to impersonate a phone.
type Store struct {
	mu      sync.RWMutex
	path    string
	modTime time.Time
	devices map[string]*Device
	byHash  map[string]*Device
}

func Open(dir string) (*Store, error) {
	if err := os.MkdirAll(dir, 0o700); err != nil {
		return nil, err
	}
	s := &Store{path: filepath.Join(dir, "devices.json")}
	if err := s.load(); err != nil {
		return nil, err
	}
	return s, nil
}

func (s *Store) load() error {
	devices := map[string]*Device{}
	info, err := os.Stat(s.path)
	switch {
	case errors.Is(err, os.ErrNotExist):
	case err != nil:
		return err
	default:
		raw, err := os.ReadFile(s.path)
		if err != nil {
			return err
		}
		var list []*Device
		if err := json.Unmarshal(raw, &list); err != nil {
			return err
		}
		for _, d := range list {
			devices[d.ID] = d
		}
		s.modTime = info.ModTime()
	}
	s.devices = devices
	s.byHash = make(map[string]*Device, len(devices))
	for _, d := range devices {
		s.byHash[d.TokenHash] = d
	}
	return nil
}

// refresh picks up edits made by the CLI while the server is running.
func (s *Store) refresh() {
	info, err := os.Stat(s.path)
	if err != nil || info.ModTime().Equal(s.modTime) {
		return
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	_ = s.load()
}

func (s *Store) save() error {
	list := make([]*Device, 0, len(s.devices))
	for _, d := range s.devices {
		list = append(list, d)
	}
	sort.Slice(list, func(i, j int) bool { return list[i].CreatedAt.Before(list[j].CreatedAt) })
	raw, err := json.MarshalIndent(list, "", "  ")
	if err != nil {
		return err
	}
	tmp := s.path + ".tmp"
	if err := os.WriteFile(tmp, raw, 0o600); err != nil {
		return err
	}
	if err := os.Rename(tmp, s.path); err != nil {
		return err
	}
	if info, err := os.Stat(s.path); err == nil {
		s.modTime = info.ModTime()
	}
	return nil
}

func (s *Store) Create(name string, role Role) (Device, string, error) {
	token := randomString(32)
	d := &Device{
		ID:        hex.EncodeToString(randomBytes(8)),
		Name:      name,
		Role:      role,
		TokenHash: HashToken(token),
		CreatedAt: time.Now().UTC(),
	}
	s.refresh()
	s.mu.Lock()
	defer s.mu.Unlock()
	s.devices[d.ID] = d
	s.byHash[d.TokenHash] = d
	if err := s.save(); err != nil {
		delete(s.devices, d.ID)
		delete(s.byHash, d.TokenHash)
		return Device{}, "", err
	}
	return *d, token, nil
}

func (s *Store) Authenticate(token string) (Device, bool) {
	if token == "" {
		return Device{}, false
	}
	s.refresh()
	s.mu.RLock()
	defer s.mu.RUnlock()
	d, ok := s.byHash[HashToken(token)]
	if !ok {
		return Device{}, false
	}
	return *d, true
}

func (s *Store) Get(id string) (Device, bool) {
	s.refresh()
	s.mu.RLock()
	defer s.mu.RUnlock()
	d, ok := s.devices[id]
	if !ok {
		return Device{}, false
	}
	return *d, true
}

func (s *Store) List() []Device {
	s.refresh()
	s.mu.RLock()
	defer s.mu.RUnlock()
	out := make([]Device, 0, len(s.devices))
	for _, d := range s.devices {
		out = append(out, *d)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].CreatedAt.Before(out[j].CreatedAt) })
	return out
}

func (s *Store) Delete(id string) error {
	s.refresh()
	s.mu.Lock()
	defer s.mu.Unlock()
	d, ok := s.devices[id]
	if !ok {
		return ErrNotFound
	}
	delete(s.devices, id)
	delete(s.byHash, d.TokenHash)
	return s.save()
}

func HashToken(token string) string {
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:])
}

func randomBytes(n int) []byte {
	b := make([]byte, n)
	if _, err := rand.Read(b); err != nil {
		panic(err)
	}
	return b
}

func randomString(n int) string {
	return base64.RawURLEncoding.EncodeToString(randomBytes(n))
}
