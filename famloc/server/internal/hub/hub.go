package hub

import (
	"context"
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"sync"
	"time"
)

// Reply is an encrypted location blob as the phone sent it. The server never sees the key.
type Reply struct {
	DeviceID string    `json:"id"`
	ReqID    string    `json:"req"`
	Blob     string    `json:"blob"`
	At       time.Time `json:"at"`
}

type Conn struct {
	DeviceID string
	out      chan []byte
	close    func()
}

func (c *Conn) Out() <-chan []byte { return c.out }

type pending struct {
	waiting map[string]bool
	replies chan Reply
}

type Hub struct {
	mu       sync.Mutex
	conns    map[string]*Conn
	pending  map[string]*pending
	last     map[string]Reply
	lastSeen map[string]time.Time
}

func New() *Hub {
	return &Hub{
		conns:    map[string]*Conn{},
		pending:  map[string]*pending{},
		last:     map[string]Reply{},
		lastSeen: map[string]time.Time{},
	}
}

// Attach registers a phone's socket, closing any older socket for the same device.
func (h *Hub) Attach(deviceID string, closeFn func()) *Conn {
	c := &Conn{DeviceID: deviceID, out: make(chan []byte, 4), close: closeFn}
	h.mu.Lock()
	old := h.conns[deviceID]
	h.conns[deviceID] = c
	h.lastSeen[deviceID] = time.Now().UTC()
	h.mu.Unlock()
	if old != nil {
		old.close()
	}
	return c
}

func (h *Hub) Detach(c *Conn) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.conns[c.DeviceID] == c {
		delete(h.conns, c.DeviceID)
	}
	h.lastSeen[c.DeviceID] = time.Now().UTC()
}

func (h *Hub) Touch(deviceID string) {
	h.mu.Lock()
	h.lastSeen[deviceID] = time.Now().UTC()
	h.mu.Unlock()
}

func (h *Hub) Kick(deviceID string) {
	h.mu.Lock()
	c := h.conns[deviceID]
	delete(h.last, deviceID)
	h.mu.Unlock()
	if c != nil {
		c.close()
	}
}

type Status struct {
	Online   bool
	LastSeen time.Time
	Last     *Reply
}

func (h *Hub) Status(deviceID string) Status {
	h.mu.Lock()
	defer h.mu.Unlock()
	st := Status{Online: h.conns[deviceID] != nil, LastSeen: h.lastSeen[deviceID]}
	if r, ok := h.last[deviceID]; ok {
		st.Last = &r
	}
	return st
}

// Locate asks every online target for a fresh fix and waits until they all answer or ctx ends.
func (h *Hub) Locate(ctx context.Context, ids []string) map[string]Reply {
	req := newID()
	msg, _ := json.Marshal(map[string]string{"t": "locate", "req": req})
	p := &pending{waiting: map[string]bool{}, replies: make(chan Reply, len(ids))}

	h.mu.Lock()
	for _, id := range ids {
		c := h.conns[id]
		if c == nil {
			continue
		}
		select {
		case c.out <- msg:
			p.waiting[id] = true
		default:
		}
	}
	expected := len(p.waiting)
	h.pending[req] = p
	h.mu.Unlock()

	defer func() {
		h.mu.Lock()
		delete(h.pending, req)
		h.mu.Unlock()
	}()

	got := make(map[string]Reply, expected)
	for len(got) < expected {
		select {
		case r := <-p.replies:
			got[r.DeviceID] = r
		case <-ctx.Done():
			return got
		}
	}
	return got
}

// Deliver accepts a reply only if it answers an open request addressed to that device.
func (h *Hub) Deliver(deviceID, req, blob string) bool {
	h.mu.Lock()
	defer h.mu.Unlock()
	p := h.pending[req]
	if p == nil || !p.waiting[deviceID] {
		return false
	}
	p.waiting[deviceID] = false
	r := Reply{DeviceID: deviceID, ReqID: req, Blob: blob, At: time.Now().UTC()}
	h.last[deviceID] = r
	h.lastSeen[deviceID] = r.At
	p.replies <- r
	return true
}

func newID() string {
	b := make([]byte, 12)
	if _, err := rand.Read(b); err != nil {
		panic(err)
	}
	return hex.EncodeToString(b)
}
