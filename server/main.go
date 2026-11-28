// lockin-server stores Lock-in's study data and serves the web app.
//
//	LOCKIN_TOKEN  shared secret every client sends as "Authorization: Bearer <token>" (required, 24+ chars)
//	LOCKIN_DB     SQLite file (default /data/lockin.db)
//	LOCKIN_WEB    directory with the web app, "" to serve only the API (default /app/web)
//	LOCKIN_FILES  directory holding lock-in.apk, served at /lock-in.apk (default /files)
//	LOCKIN_ADDR   listen address (default :8080)
package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"
)

func env(k, def string) string {
	if v, ok := os.LookupEnv(k); ok {
		return v
	}
	return def
}

func main() {
	token := os.Getenv("LOCKIN_TOKEN")
	if len(token) < 24 {
		log.Fatal("LOCKIN_TOKEN must be set to a random string of at least 24 characters (try: openssl rand -hex 24)")
	}
	store, err := OpenStore(env("LOCKIN_DB", "/data/lockin.db"))
	if err != nil {
		log.Fatal(err)
	}
	defer store.Close()

	srv := &http.Server{
		Addr:              env("LOCKIN_ADDR", ":8080"),
		Handler:           (&Server{store: store, token: token, now: time.Now}).routes(env("LOCKIN_WEB", "/app/web"), env("LOCKIN_FILES", "/files")),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      30 * time.Second,
	}
	go func() {
		log.Printf("lockin-server listening on %s", srv.Addr)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatal(err)
		}
	}()
	stop := make(chan os.Signal, 1)
	signal.Notify(stop, syscall.SIGINT, syscall.SIGTERM)
	<-stop
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = srv.Shutdown(ctx)
}
