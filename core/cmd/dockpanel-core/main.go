package main

import (
	"context"
	"flag"
	"fmt"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"dockpanel/core/internal/adb"
	"dockpanel/core/internal/auth"
	"dockpanel/core/internal/config"
	"dockpanel/core/internal/hub"
)

func main() {
	cfgPath := flag.String("config", config.DefaultPath(), "path to DockPanel Core config file")
	wsPort := flag.Int("ws-port", 0, "WebSocket server port on 127.0.0.1 (overrides config)")
	apiPort := flag.Int("api-port", 0, "Studio HTTP control API port on 127.0.0.1 (overrides config)")
	serial := flag.String("serial", "", "Preferred Android device serial (overrides config)")
	noADB := flag.Bool("no-adb", false, "Disable automatic ADB discovery and reverse forwarding")
	flag.Parse()

	cfg, err := config.Load(*cfgPath)
	if err != nil {
		log.Printf("warning: loading config failed, using defaults: %v", err)
		cfg = config.Default()
	}
	if *wsPort > 0 {
		cfg.WSPort = *wsPort
	}
	if *apiPort > 0 {
		cfg.APIPort = *apiPort
	}
	if *serial != "" {
		cfg.ADBSerial = *serial
	}
	if *noADB {
		cfg.AutoADB = false
	}

	studioToken, err := auth.LoadOrCreate(auth.DefaultTokenPath())
	if err != nil {
		log.Fatalf("failed to initialize Studio auth token: %v", err)
	}

	var adbMgr *adb.Manager
	if cfg.AutoADB {
		adbMgr = adb.NewManager(cfg.ADBSerial, cfg.WSPort)
	}

	h := hub.New(cfg.WSPort, cfg.APIPort, adbMgr)

	wsMux := http.NewServeMux()
	wsMux.HandleFunc("/ws", h.ServeWS)
	wsMux.HandleFunc("/health", func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write([]byte("ok"))
	})

	apiMux := http.NewServeMux()
	h.RegisterAPI(apiMux)

	wsSrv := &http.Server{
		Addr:    fmt.Sprintf("127.0.0.1:%d", cfg.WSPort),
		Handler: wsMux,
	}
	apiSrv := &http.Server{
		Addr: fmt.Sprintf("127.0.0.1:%d", cfg.APIPort),
		Handler: http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			// Block cross-origin browser CSRF requests against the loopback Studio API.
			if orig := r.Header.Get("Origin"); orig != "" {
				http.Error(w, "Cross-origin request rejected", http.StatusForbidden)
				return
			}
			// Require CSPRNG bearer token on all mutating endpoints and screenshot capture.
			needsAuth := r.Method != http.MethodGet && r.Method != http.MethodHead && r.Method != http.MethodOptions
			if r.URL.Path == "/api/device/screenshot" {
				needsAuth = true
			}
			if needsAuth {
				if err := auth.Verify(studioToken, r.Header.Get("X-DockPanel-Token")); err != nil {
					w.Header().Set("Content-Type", "application/json; charset=utf-8")
					w.WriteHeader(http.StatusUnauthorized)
					_, _ = w.Write([]byte(`{"ok":false,"error":"unauthorized: valid X-DockPanel-Token required"}`))
					return
				}
			}
			apiMux.ServeHTTP(w, r)
		}),
	}

	stopCh := make(chan struct{})
	sigCh := make(chan os.Signal, 1)
	signal.Notify(sigCh, syscall.SIGINT, syscall.SIGTERM)
	h.SetShutdownCallback(func() {
		select {
		case sigCh <- syscall.SIGTERM:
		default:
		}
	})

	h.StartADBMonitor(stopCh)

	go func() {
		log.Printf("DockPanel Core v%s WebSocket listening on ws://%s/ws", hub.CoreVersion, wsSrv.Addr)
		if err := wsSrv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("ws server error: %v", err)
		}
	}()
	go func() {
		log.Printf("DockPanel Core v%s Studio API listening on http://%s/api/status", hub.CoreVersion, apiSrv.Addr)
		if err := apiSrv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("api server error: %v", err)
		}
	}()

	sig := <-sigCh
	log.Printf("DockPanel Core shutting down on %v", sig)
	h.StopMetrics()
	close(stopCh)
	ctx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
	defer cancel()
	_ = wsSrv.Shutdown(ctx)
	_ = apiSrv.Shutdown(ctx)
}
