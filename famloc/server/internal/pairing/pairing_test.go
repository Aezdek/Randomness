package pairing

import "testing"

// The Android app's PairingTest decodes this exact string; keep them in sync.
func TestEncodeMatchesAppFixture(t *testing.T) {
	got := Encode(Payload{V: 1, Server: "https://loc.example.com", ID: "0011", Token: "tok"})
	want := "famloc:eyJ2IjoxLCJzIjoiaHR0cHM6Ly9sb2MuZXhhbXBsZS5jb20iLCJpZCI6IjAwMTEiLCJ0IjoidG9rIn0"
	if got != want {
		t.Fatalf("got %s", got)
	}
}
