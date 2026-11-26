package api

import (
	"bytes"
	"encoding/json"
	"io"
	"log/slog"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"famloc/internal/hub"
	"famloc/internal/store"

	"github.com/gorilla/websocket"
)

type fixture struct {
	srv   *httptest.Server
	store *store.Store
}

func newFixture(t *testing.T) *fixture {
	t.Helper()
	st, err := store.Open(t.TempDir())
	if err != nil {
		t.Fatal(err)
	}
	s := New(st, hub.New(), Config{LocateTimeout: 2 * time.Second}, slog.New(slog.NewTextHandler(io.Discard, nil)))
	srv := httptest.NewServer(s.Handler())
	t.Cleanup(srv.Close)
	return &fixture{srv: srv, store: st}
}

func (f *fixture) enroll(t *testing.T, name string, role store.Role) (store.Device, string) {
	t.Helper()
	d, token, err := f.store.Create(name, role)
	if err != nil {
		t.Fatal(err)
	}
	return d, token
}

func (f *fixture) call(t *testing.T, method, path, token string, body any) *http.Response {
	t.Helper()
	var buf io.Reader
	if body != nil {
		raw, _ := json.Marshal(body)
		buf = bytes.NewReader(raw)
	}
	req, _ := http.NewRequest(method, f.srv.URL+path, buf)
	if token != "" {
		req.Header.Set("Authorization", "Bearer "+token)
	}
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { resp.Body.Close() })
	return resp
}

// phone connects a socket that answers every locate with blob, like the app does.
func (f *fixture) phone(t *testing.T, token, blob string) (*websocket.Conn, <-chan struct{}) {
	t.Helper()
	url := "ws" + strings.TrimPrefix(f.srv.URL, "http") + "/ws"
	ws, _, err := websocket.DefaultDialer.Dial(url, http.Header{"Authorization": {"Bearer " + token}})
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { ws.Close() })
	closed := make(chan struct{})
	go func() {
		defer close(closed)
		for {
			var m map[string]string
			if err := ws.ReadJSON(&m); err != nil {
				return
			}
			if m["t"] == "locate" {
				_ = ws.WriteJSON(map[string]string{"t": "loc", "req": m["req"], "blob": blob})
			}
		}
	}()
	return ws, closed
}

func TestRejectsMissingAndBadTokens(t *testing.T) {
	f := newFixture(t)
	for _, tok := range []string{"", "nope"} {
		if got := f.call(t, "GET", "/api/me", tok, nil).StatusCode; got != http.StatusUnauthorized {
			t.Fatalf("token %q: got %d", tok, got)
		}
	}
}

func TestMembersCannotLocateOrEnroll(t *testing.T) {
	f := newFixture(t)
	_, member := f.enroll(t, "Kid", store.RoleMember)
	if got := f.call(t, "POST", "/api/locate", member, nil).StatusCode; got != http.StatusForbidden {
		t.Fatalf("locate: got %d", got)
	}
	if got := f.call(t, "POST", "/api/devices", member, createRequest{Name: "x", Role: store.RoleAdmin}).StatusCode; got != http.StatusForbidden {
		t.Fatalf("enroll: got %d", got)
	}
}

func TestLocateRelaysBlobsAndFallsBackToLastKnown(t *testing.T) {
	f := newFixture(t)
	_, admin := f.enroll(t, "Dad", store.RoleAdmin)
	mom, momTok := f.enroll(t, "Mom", store.RoleMember)
	kid, _ := f.enroll(t, "Kid", store.RoleMember)
	ws, _ := f.phone(t, momTok, "cipher-mom")
	time.Sleep(50 * time.Millisecond)

	resp := f.call(t, "POST", "/api/locate", admin, locateRequest{IDs: []string{mom.ID, kid.ID}})
	var out []locateResult
	_ = json.NewDecoder(resp.Body).Decode(&out)
	if len(out) != 2 {
		t.Fatalf("got %d results", len(out))
	}
	if r := out[0]; !r.Fresh || r.Blob != "cipher-mom" || r.Req == "" {
		t.Fatalf("mom: %+v", r)
	}
	if r := out[1]; r.Online || r.Fresh || r.Blob != "" {
		t.Fatalf("kid should be offline with nothing: %+v", r)
	}

	ws.Close()
	time.Sleep(50 * time.Millisecond)
	resp = f.call(t, "POST", "/api/locate", admin, locateRequest{IDs: []string{mom.ID}})
	out = nil
	_ = json.NewDecoder(resp.Body).Decode(&out)
	if r := out[0]; r.Fresh || r.Online || r.Blob != "cipher-mom" {
		t.Fatalf("expected last-known: %+v", r)
	}
}

func TestUnsolicitedRepliesAreIgnored(t *testing.T) {
	h := hub.New()
	if h.Deliver("mom", "made-up", "blob") {
		t.Fatal("accepted a reply to a request that was never sent")
	}
	if h.Status("mom").Last != nil {
		t.Fatal("stored an unsolicited blob")
	}
}

func TestRevokedDeviceLosesAccess(t *testing.T) {
	f := newFixture(t)
	_, admin := f.enroll(t, "Dad", store.RoleAdmin)
	kid, kidTok := f.enroll(t, "Kid", store.RoleMember)
	_, closed := f.phone(t, kidTok, "x")

	if got := f.call(t, "DELETE", "/api/devices/"+kid.ID, admin, nil).StatusCode; got != http.StatusNoContent {
		t.Fatalf("delete: got %d", got)
	}
	if got := f.call(t, "GET", "/api/me", kidTok, nil).StatusCode; got != http.StatusUnauthorized {
		t.Fatalf("revoked token still works: %d", got)
	}
	select {
	case <-closed:
	case <-time.After(time.Second):
		t.Fatal("socket stayed open after revoke")
	}
}

func TestEnrollReturnsUsableToken(t *testing.T) {
	f := newFixture(t)
	_, admin := f.enroll(t, "Dad", store.RoleAdmin)
	resp := f.call(t, "POST", "/api/devices", admin, createRequest{Name: "Grandma", Role: store.RoleMember})
	var created createResponse
	_ = json.NewDecoder(resp.Body).Decode(&created)
	if resp.StatusCode != http.StatusCreated || created.Token == "" {
		t.Fatalf("got %d %+v", resp.StatusCode, created)
	}
	if got := f.call(t, "GET", "/api/me", created.Token, nil).StatusCode; got != http.StatusOK {
		t.Fatalf("new token rejected: %d", got)
	}
	raw, _ := json.Marshal(f.store.List())
	if bytes.Contains(raw, []byte(created.Token)) {
		t.Fatal("plaintext token persisted")
	}
}
