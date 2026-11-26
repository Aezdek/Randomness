package api

import (
	"context"
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"
	"strings"
	"sync"
	"time"
	"unicode/utf8"

	"famloc/internal/hub"
	"famloc/internal/store"
)

type Config struct {
	LocateTimeout     time.Duration
	LocateMinInterval time.Duration
}

type Server struct {
	store *store.Store
	hub   *hub.Hub
	cfg   Config
	log   *slog.Logger

	rlMu       sync.Mutex
	lastLocate map[string]time.Time
}

func New(st *store.Store, h *hub.Hub, cfg Config, log *slog.Logger) *Server {
	return &Server{store: st, hub: h, cfg: cfg, log: log, lastLocate: map[string]time.Time{}}
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, _ *http.Request) { w.WriteHeader(http.StatusNoContent) })
	mux.Handle("GET /ws", s.auth(http.HandlerFunc(s.handleSocket)))
	mux.Handle("GET /api/me", s.auth(http.HandlerFunc(s.handleMe)))
	mux.Handle("GET /api/devices", s.auth(s.admin(http.HandlerFunc(s.handleListDevices))))
	mux.Handle("POST /api/devices", s.auth(s.admin(http.HandlerFunc(s.handleCreateDevice))))
	mux.Handle("DELETE /api/devices/{id}", s.auth(s.admin(http.HandlerFunc(s.handleDeleteDevice))))
	mux.Handle("POST /api/locate", s.auth(s.admin(http.HandlerFunc(s.handleLocate))))
	return securityHeaders(mux)
}

type ctxKey struct{}

func deviceFrom(r *http.Request) store.Device { return r.Context().Value(ctxKey{}).(store.Device) }

func (s *Server) auth(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		token, ok := strings.CutPrefix(r.Header.Get("Authorization"), "Bearer ")
		dev, valid := s.store.Authenticate(token)
		if !ok || !valid {
			writeError(w, http.StatusUnauthorized, "unauthorized")
			return
		}
		next.ServeHTTP(w, r.WithContext(context.WithValue(r.Context(), ctxKey{}, dev)))
	})
}

func (s *Server) admin(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if deviceFrom(r).Role != store.RoleAdmin {
			writeError(w, http.StatusForbidden, "admin only")
			return
		}
		next.ServeHTTP(w, r)
	})
}

type deviceView struct {
	ID       string     `json:"id"`
	Name     string     `json:"name"`
	Role     store.Role `json:"role"`
	Online   bool       `json:"online"`
	LastSeen *time.Time `json:"lastSeen,omitempty"`
}

func (s *Server) view(d store.Device) deviceView {
	st := s.hub.Status(d.ID)
	v := deviceView{ID: d.ID, Name: d.Name, Role: d.Role, Online: st.Online}
	if !st.LastSeen.IsZero() {
		v.LastSeen = &st.LastSeen
	}
	return v
}

func (s *Server) handleMe(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, s.view(deviceFrom(r)))
}

func (s *Server) handleListDevices(w http.ResponseWriter, _ *http.Request) {
	devices := s.store.List()
	out := make([]deviceView, 0, len(devices))
	for _, d := range devices {
		out = append(out, s.view(d))
	}
	writeJSON(w, http.StatusOK, out)
}

type createRequest struct {
	Name string     `json:"name"`
	Role store.Role `json:"role"`
}

type createResponse struct {
	ID    string     `json:"id"`
	Name  string     `json:"name"`
	Role  store.Role `json:"role"`
	Token string     `json:"token"`
}

func (s *Server) handleCreateDevice(w http.ResponseWriter, r *http.Request) {
	var req createRequest
	if err := decode(w, r, &req); err != nil {
		writeError(w, http.StatusBadRequest, "bad request")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	if n := utf8.RuneCountInString(req.Name); n == 0 || n > 40 || !req.Role.Valid() {
		writeError(w, http.StatusBadRequest, "name must be 1-40 characters and role admin or member")
		return
	}
	d, token, err := s.store.Create(req.Name, req.Role)
	if err != nil {
		s.log.Error("create device", "err", err)
		writeError(w, http.StatusInternalServerError, "could not save device")
		return
	}
	s.log.Info("device created", "by", deviceFrom(r).ID, "id", d.ID, "role", d.Role)
	writeJSON(w, http.StatusCreated, createResponse{ID: d.ID, Name: d.Name, Role: d.Role, Token: token})
}

func (s *Server) handleDeleteDevice(w http.ResponseWriter, r *http.Request) {
	id := r.PathValue("id")
	if err := s.store.Delete(id); err != nil {
		if errors.Is(err, store.ErrNotFound) {
			writeError(w, http.StatusNotFound, "not found")
			return
		}
		writeError(w, http.StatusInternalServerError, "could not delete device")
		return
	}
	s.hub.Kick(id)
	s.log.Info("device revoked", "by", deviceFrom(r).ID, "id", id)
	w.WriteHeader(http.StatusNoContent)
}

type locateRequest struct {
	IDs []string `json:"ids"`
}

type locateResult struct {
	ID     string     `json:"id"`
	Name   string     `json:"name"`
	Online bool       `json:"online"`
	Fresh  bool       `json:"fresh"`
	Req    string     `json:"req,omitempty"`
	Blob   string     `json:"blob,omitempty"`
	At     *time.Time `json:"at,omitempty"`
}

func (s *Server) handleLocate(w http.ResponseWriter, r *http.Request) {
	caller := deviceFrom(r)
	if !s.allowLocate(caller.ID) {
		writeError(w, http.StatusTooManyRequests, "slow down")
		return
	}
	var req locateRequest
	if r.ContentLength != 0 {
		if err := decode(w, r, &req); err != nil {
			writeError(w, http.StatusBadRequest, "bad request")
			return
		}
	}

	var targets []store.Device
	if len(req.IDs) == 0 {
		targets = s.store.List()
	} else {
		for _, id := range req.IDs {
			if d, ok := s.store.Get(id); ok {
				targets = append(targets, d)
			}
		}
	}
	ids := make([]string, len(targets))
	for i, d := range targets {
		ids[i] = d.ID
	}

	ctx, cancel := context.WithTimeout(r.Context(), s.cfg.LocateTimeout)
	defer cancel()
	fresh := s.hub.Locate(ctx, ids)

	out := make([]locateResult, 0, len(targets))
	for _, d := range targets {
		st := s.hub.Status(d.ID)
		res := locateResult{ID: d.ID, Name: d.Name, Online: st.Online}
		reply, ok := fresh[d.ID]
		if ok {
			res.Fresh = true
		} else if st.Last != nil {
			reply, ok = *st.Last, true
		}
		if ok {
			at := reply.At
			res.Req, res.Blob, res.At = reply.ReqID, reply.Blob, &at
		}
		out = append(out, res)
	}
	s.log.Info("locate", "by", caller.ID, "asked", len(ids), "answered", len(fresh))
	writeJSON(w, http.StatusOK, out)
}

func (s *Server) allowLocate(id string) bool {
	s.rlMu.Lock()
	defer s.rlMu.Unlock()
	now := time.Now()
	if now.Sub(s.lastLocate[id]) < s.cfg.LocateMinInterval {
		return false
	}
	s.lastLocate[id] = now
	return true
}

func decode(w http.ResponseWriter, r *http.Request, v any) error {
	dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096))
	dec.DisallowUnknownFields()
	return dec.Decode(v)
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}

func writeError(w http.ResponseWriter, status int, msg string) {
	writeJSON(w, status, map[string]string{"error": msg})
}

func securityHeaders(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Cache-Control", "no-store")
		w.Header().Set("X-Content-Type-Options", "nosniff")
		next.ServeHTTP(w, r)
	})
}
