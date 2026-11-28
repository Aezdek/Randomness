package main

import (
	"crypto/subtle"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

const (
	maxBody    = 2 << 20
	maxChanges = 5000
	pageSize   = 1000
	maxData    = 8 << 10
	futureSkew = 5 * time.Minute
)

var kinds = map[string]bool{"block": true, "topic": true, "todo": true, "cs": true}
var idPattern = regexp.MustCompile(`^[\p{L}\p{N} ,.'&()/:_+-]{1,200}$`)

type syncRequest struct {
	DeviceID string   `json:"deviceId"`
	Since    int64    `json:"since"`
	Changes  []Entity `json:"changes"`
}

type syncResponse struct {
	Rev     int64    `json:"rev"`
	Changes []Entity `json:"changes"`
	More    bool     `json:"more"`
}

type Server struct {
	store *Store
	token string
	now   func() time.Time
}

func (s *Server) routes(webDir, filesDir string) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/health", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, map[string]bool{"ok": true})
	})
	mux.HandleFunc("POST /api/sync", s.auth(s.sync))
	mux.HandleFunc("/api/", func(w http.ResponseWriter, r *http.Request) {
		writeError(w, http.StatusNotFound, "not found")
	})
	if filesDir != "" {
		// The latest signed APK, e.g. https://study.aezdek.xyz/lock-in.apk
		mux.HandleFunc("GET /lock-in.apk", func(w http.ResponseWriter, r *http.Request) {
			w.Header().Set("Content-Type", "application/vnd.android.package-archive")
			w.Header().Set("Content-Disposition", `attachment; filename="lock-in.apk"`)
			w.Header().Set("Cache-Control", "no-cache")
			http.ServeFile(w, r, filepath.Join(filesDir, "lock-in.apk"))
		})
	}
	if webDir != "" {
		mux.Handle("/", webHandler(webDir))
	}
	return withCommonHeaders(mux)
}

func (s *Server) auth(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		got, ok := strings.CutPrefix(r.Header.Get("Authorization"), "Bearer ")
		if !ok || subtle.ConstantTimeCompare([]byte(got), []byte(s.token)) != 1 {
			writeError(w, http.StatusUnauthorized, "bad token")
			return
		}
		next(w, r)
	}
}

func (s *Server) sync(w http.ResponseWriter, r *http.Request) {
	var req syncRequest
	dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, maxBody))
	if err := dec.Decode(&req); err != nil {
		writeError(w, http.StatusBadRequest, "invalid JSON")
		return
	}
	if len(req.Changes) > maxChanges {
		writeError(w, http.StatusRequestEntityTooLarge, "too many changes in one request")
		return
	}
	limit := s.now().Add(futureSkew).UnixMilli()
	for i := range req.Changes {
		e := &req.Changes[i]
		if err := validate(e); err != nil {
			writeError(w, http.StatusBadRequest, err.Error())
			return
		}
		// A device whose clock runs far ahead would otherwise win every conflict forever.
		if e.UpdatedAt > limit {
			e.UpdatedAt = limit
		}
	}
	rev, out, more, err := s.store.Apply(r.Context(), req.Changes, max(req.Since, 0), pageSize)
	if err != nil {
		log.Printf("sync: %v", err)
		writeError(w, http.StatusInternalServerError, "storage error")
		return
	}
	writeJSON(w, http.StatusOK, syncResponse{Rev: rev, Changes: out, More: more})
}

func validate(e *Entity) error {
	switch {
	case !kinds[e.Kind]:
		return errors.New("unknown kind " + e.Kind)
	case !idPattern.MatchString(e.ID):
		return errors.New("bad id")
	case e.Origin == "" || len(e.Origin) > 64:
		return errors.New("bad origin")
	case e.UpdatedAt <= 0:
		return errors.New("bad updatedAt")
	case len(e.Data) > maxData:
		return errors.New("record too large")
	}
	if len(e.Data) == 0 || string(e.Data) == "null" {
		e.Data = json.RawMessage("{}")
	}
	var obj map[string]any
	if err := json.Unmarshal(e.Data, &obj); err != nil {
		return errors.New("data must be an object")
	}
	return nil
}

func webHandler(dir string) http.Handler {
	files := http.FileServer(http.Dir(dir))
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		// The service worker and the page must revalidate so updates reach phones quickly.
		if r.URL.Path == "/" || strings.HasSuffix(r.URL.Path, ".html") || strings.HasSuffix(r.URL.Path, "sw.js") {
			w.Header().Set("Cache-Control", "no-cache")
		}
		files.ServeHTTP(w, r)
	})
}

func withCommonHeaders(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		h := w.Header()
		h.Set("X-Content-Type-Options", "nosniff")
		h.Set("Referrer-Policy", "no-referrer")
		h.Set("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; img-src 'self' data:")
		if strings.HasPrefix(r.URL.Path, "/api/") {
			h.Set("Cache-Control", "no-store")
		}
		next.ServeHTTP(w, r)
	})
}

func writeJSON(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(code)
	_ = json.NewEncoder(w).Encode(v)
}

func writeError(w http.ResponseWriter, code int, msg string) {
	writeJSON(w, code, map[string]string{"error": msg})
}
