package main

import (
	"bytes"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"testing"
	"time"
)

const testToken = "test-token-0123456789abcdef"

func newTestServer(t *testing.T) *httptest.Server {
	t.Helper()
	store, err := OpenStore(filepath.Join(t.TempDir(), "t.db"))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { store.Close() })
	now := func() time.Time { return time.UnixMilli(1_000_000) }
	files := t.TempDir()
	_ = os.WriteFile(filepath.Join(files, "lock-in.apk"), []byte("PK-apk"), 0o644)
	ts := httptest.NewServer((&Server{store: store, token: testToken, now: now}).routes("", files))
	t.Cleanup(ts.Close)
	return ts
}

func post(t *testing.T, ts *httptest.Server, token string, req syncRequest) (int, syncResponse) {
	t.Helper()
	body, _ := json.Marshal(req)
	r, _ := http.NewRequest(http.MethodPost, ts.URL+"/api/sync", bytes.NewReader(body))
	r.Header.Set("Authorization", "Bearer "+token)
	res, err := http.DefaultClient.Do(r)
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	var out syncResponse
	_ = json.NewDecoder(res.Body).Decode(&out)
	return res.StatusCode, out
}

func ent(id string, at int64, origin string, done bool) Entity {
	data, _ := json.Marshal(map[string]bool{"done": done})
	return Entity{Kind: "block", ID: id, Data: data, UpdatedAt: at, Origin: origin}
}

func TestRejectsBadToken(t *testing.T) {
	ts := newTestServer(t)
	if code, _ := post(t, ts, "nope", syncRequest{}); code != http.StatusUnauthorized {
		t.Fatalf("got %d", code)
	}
}

func TestLastWriterWinsAndRetriesAreIdempotent(t *testing.T) {
	ts := newTestServer(t)
	_, r1 := post(t, ts, testToken, syncRequest{DeviceID: "phone", Changes: []Entity{ent("2026-11-28-0", 100, "phone", true)}})
	if r1.Rev != 1 || len(r1.Changes) != 1 {
		t.Fatalf("first push: %+v", r1)
	}
	// Same request again (lost response): no new rev.
	_, again := post(t, ts, testToken, syncRequest{DeviceID: "phone", Since: 1, Changes: []Entity{ent("2026-11-28-0", 100, "phone", true)}})
	if again.Rev != 1 || len(again.Changes) != 0 {
		t.Fatalf("retry changed state: %+v", again)
	}
	// Older edit from the web loses; the web gets the winning version back.
	_, web := post(t, ts, testToken, syncRequest{DeviceID: "web", Changes: []Entity{ent("2026-11-28-0", 50, "web", false)}})
	if web.Rev != 1 || len(web.Changes) != 1 || web.Changes[0].Origin != "phone" {
		t.Fatalf("older write won: %+v", web)
	}
	// Newer edit wins.
	_, newer := post(t, ts, testToken, syncRequest{DeviceID: "web", Since: 1, Changes: []Entity{ent("2026-11-28-0", 200, "web", false)}})
	if newer.Rev != 2 || newer.Changes[0].Origin != "web" {
		t.Fatalf("newer write lost: %+v", newer)
	}
}

func TestPaging(t *testing.T) {
	ts := newTestServer(t)
	var changes []Entity
	for i := 0; i < pageSize+5; i++ {
		changes = append(changes, ent("b"+string(rune('a'+i%26))+jsonNum(i), int64(i+1), "phone", true))
	}
	_, first := post(t, ts, testToken, syncRequest{DeviceID: "x", Changes: changes})
	if !first.More || len(first.Changes) != pageSize || first.Rev != pageSize {
		t.Fatalf("page 1: more=%v n=%d rev=%d", first.More, len(first.Changes), first.Rev)
	}
	_, second := post(t, ts, testToken, syncRequest{DeviceID: "x", Since: first.Rev})
	if second.More || len(second.Changes) != 5 || second.Rev != int64(pageSize+5) {
		t.Fatalf("page 2: more=%v n=%d rev=%d", second.More, len(second.Changes), second.Rev)
	}
}

func TestClampsFutureTimestampsAndValidates(t *testing.T) {
	ts := newTestServer(t)
	_, r := post(t, ts, testToken, syncRequest{DeviceID: "x", Changes: []Entity{ent("a", 9_999_999_999_999, "x", true)}})
	if r.Changes[0].UpdatedAt != 1_000_000+futureSkew.Milliseconds() {
		t.Fatalf("not clamped: %d", r.Changes[0].UpdatedAt)
	}
	bad := Entity{Kind: "evil", ID: "a", UpdatedAt: 1, Origin: "x"}
	if code, _ := post(t, ts, testToken, syncRequest{Changes: []Entity{bad}}); code != http.StatusBadRequest {
		t.Fatalf("bad kind accepted: %d", code)
	}
}

func jsonNum(i int) string { b, _ := json.Marshal(i); return string(b) }

func TestServesApk(t *testing.T) {
	ts := newTestServer(t)
	res, err := http.Get(ts.URL + "/lock-in.apk")
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	body, _ := io.ReadAll(res.Body)
	if res.StatusCode != 200 || string(body) != "PK-apk" || res.Header.Get("Content-Type") != "application/vnd.android.package-archive" {
		t.Fatalf("got %d %q %s", res.StatusCode, body, res.Header.Get("Content-Type"))
	}
}
