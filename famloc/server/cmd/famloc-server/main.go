package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"strings"
	"syscall"
	"time"

	"famloc/internal/api"
	"famloc/internal/hub"
	"famloc/internal/pairing"
	"famloc/internal/store"
)

const usage = `famloc-server <command> [flags]

  serve   run the server
  add     enroll a device and print its pairing QR (use once, for the first admin)
  list    list enrolled devices
  revoke  remove a device

Run "famloc-server <command> -h" for flags. FAMLOC_DATA sets the default data directory.`

func main() {
	if len(os.Args) < 2 {
		fmt.Fprintln(os.Stderr, usage)
		os.Exit(2)
	}
	var err error
	switch os.Args[1] {
	case "serve":
		err = serve(os.Args[2:])
	case "add":
		err = add(os.Args[2:])
	case "list":
		err = list(os.Args[2:])
	case "revoke":
		err = revoke(os.Args[2:])
	default:
		fmt.Fprintln(os.Stderr, usage)
		os.Exit(2)
	}
	if err != nil {
		fmt.Fprintln(os.Stderr, "error:", err)
		os.Exit(1)
	}
}

func dataFlag(fs *flag.FlagSet) *string {
	def := os.Getenv("FAMLOC_DATA")
	if def == "" {
		def = "./data"
	}
	return fs.String("data", def, "data directory")
}

func serve(args []string) error {
	fs := flag.NewFlagSet("serve", flag.ExitOnError)
	data := dataFlag(fs)
	addr := fs.String("addr", ":8080", "listen address (put TLS in front: Caddy, Cloudflare Tunnel or tailscale serve)")
	timeout := fs.Duration("locate-timeout", 20*time.Second, "how long a locate waits for phones")
	interval := fs.Duration("locate-interval", 3*time.Second, "minimum time between locates per admin")
	_ = fs.Parse(args)

	log := slog.New(slog.NewTextHandler(os.Stdout, nil))
	st, err := store.Open(*data)
	if err != nil {
		return err
	}
	srv := &http.Server{
		Addr:              *addr,
		Handler:           api.New(st, hub.New(), api.Config{LocateTimeout: *timeout, LocateMinInterval: *interval}, log).Handler(),
		ReadHeaderTimeout: 10 * time.Second,
		IdleTimeout:       120 * time.Second,
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	go func() {
		<-ctx.Done()
		shutdown, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = srv.Shutdown(shutdown)
	}()
	log.Info("listening", "addr", *addr, "devices", len(st.List()))
	if err := srv.ListenAndServe(); !errors.Is(err, http.ErrServerClosed) {
		return err
	}
	return nil
}

func add(args []string) error {
	fs := flag.NewFlagSet("add", flag.ExitOnError)
	data := dataFlag(fs)
	name := fs.String("name", "", "device name, e.g. Dad")
	role := fs.String("role", "admin", "admin or member")
	url := fs.String("url", os.Getenv("FAMLOC_URL"), "public https URL of this server")
	_ = fs.Parse(args)

	r := store.Role(*role)
	switch {
	case strings.TrimSpace(*name) == "":
		return errors.New("-name is required")
	case !r.Valid():
		return errors.New("-role must be admin or member")
	case !strings.HasPrefix(*url, "https://"):
		return errors.New("-url must be the https:// address phones will use")
	}
	st, err := store.Open(*data)
	if err != nil {
		return err
	}
	d, token, err := st.Create(strings.TrimSpace(*name), r)
	if err != nil {
		return err
	}
	code := pairing.Encode(pairing.Payload{V: 1, Server: strings.TrimRight(*url, "/"), ID: d.ID, Token: token})
	fmt.Printf("Enrolled %s (%s, id %s). Scan this in FamLoc on that phone:\n\n", d.Name, d.Role, d.ID)
	pairing.PrintQR(os.Stdout, code)
	fmt.Printf("\nOr paste:\n%s\n\nThis code is a password. Do not keep it anywhere.\n", code)
	return nil
}

func list(args []string) error {
	fs := flag.NewFlagSet("list", flag.ExitOnError)
	data := dataFlag(fs)
	_ = fs.Parse(args)
	st, err := store.Open(*data)
	if err != nil {
		return err
	}
	for _, d := range st.List() {
		fmt.Printf("%s  %-7s %s  (added %s)\n", d.ID, d.Role, d.Name, d.CreatedAt.Format(time.DateOnly))
	}
	return nil
}

func revoke(args []string) error {
	fs := flag.NewFlagSet("revoke", flag.ExitOnError)
	data := dataFlag(fs)
	id := fs.String("id", "", "device id from list")
	_ = fs.Parse(args)
	st, err := store.Open(*data)
	if err != nil {
		return err
	}
	if err := st.Delete(*id); err != nil {
		return err
	}
	fmt.Println("revoked", *id)
	return nil
}
