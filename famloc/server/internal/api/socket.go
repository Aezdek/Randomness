package api

import (
	"context"
	"encoding/json"
	"net/http"
	"sync"
	"time"

	"github.com/gorilla/websocket"
)

const (
	// Phones ping every 50 s (under Cloudflare's 100 s idle cutoff); three missed pings drops the socket.
	readIdle   = 160 * time.Second
	writeWait  = 10 * time.Second
	maxMessage = 8 << 10
)

var upgrader = websocket.Upgrader{ReadBufferSize: 1024, WriteBufferSize: 1024}

type inbound struct {
	T    string `json:"t"`
	Req  string `json:"req"`
	Blob string `json:"blob"`
}

func (s *Server) handleSocket(w http.ResponseWriter, r *http.Request) {
	dev := deviceFrom(r)
	ws, err := upgrader.Upgrade(w, r, nil)
	if err != nil {
		return
	}
	ws.SetReadLimit(maxMessage)

	ctx, cancel := context.WithCancel(context.Background())
	var once sync.Once
	closeFn := func() {
		once.Do(func() {
			cancel()
			_ = ws.WriteControl(websocket.CloseMessage, websocket.FormatCloseMessage(websocket.CloseNormalClosure, "bye"), time.Now().Add(time.Second))
			_ = ws.Close()
		})
	}
	conn := s.hub.Attach(dev.ID, closeFn)
	defer s.hub.Detach(conn)
	defer closeFn()
	s.log.Info("socket up", "id", dev.ID)

	extend := func() { _ = ws.SetReadDeadline(time.Now().Add(readIdle)) }
	extend()
	ws.SetPingHandler(func(data string) error {
		if _, ok := s.store.Get(dev.ID); !ok {
			go closeFn()
			return nil
		}
		extend()
		s.hub.Touch(dev.ID)
		return ws.WriteControl(websocket.PongMessage, []byte(data), time.Now().Add(writeWait))
	})

	go func() {
		for {
			select {
			case <-ctx.Done():
				return
			case msg := <-conn.Out():
				_ = ws.SetWriteDeadline(time.Now().Add(writeWait))
				if err := ws.WriteMessage(websocket.TextMessage, msg); err != nil {
					closeFn()
					return
				}
			}
		}
	}()

	for {
		_, data, err := ws.ReadMessage()
		if err != nil {
			s.log.Info("socket down", "id", dev.ID)
			return
		}
		extend()
		var m inbound
		if json.Unmarshal(data, &m) != nil || m.T != "loc" || len(m.Blob) == 0 || len(m.Blob) > 4096 {
			continue
		}
		s.hub.Deliver(dev.ID, m.Req, m.Blob)
	}
}
