package pairing

import (
	"encoding/base64"
	"encoding/json"
	"io"

	"github.com/mdp/qrterminal/v3"
)

// Payload is what a phone scans to join. The server only ever creates payloads without
// the family key: the key is added by an admin phone and never touches the server.
type Payload struct {
	V      int    `json:"v"`
	Server string `json:"s"`
	ID     string `json:"id"`
	Token  string `json:"t"`
	Key    string `json:"k,omitempty"`
}

const Prefix = "famloc:"

func Encode(p Payload) string {
	raw, _ := json.Marshal(p)
	return Prefix + base64.RawURLEncoding.EncodeToString(raw)
}

func PrintQR(w io.Writer, text string) {
	qrterminal.GenerateWithConfig(text, qrterminal.Config{
		Level:          qrterminal.M,
		Writer:         w,
		HalfBlocks:     true,
		BlackChar:      qrterminal.BLACK_BLACK,
		WhiteChar:      qrterminal.WHITE_WHITE,
		BlackWhiteChar: qrterminal.BLACK_WHITE,
		WhiteBlackChar: qrterminal.WHITE_BLACK,
		QuietZone:      2,
	})
}
