package media

import (
	"context"
	"os/exec"
	"strconv"
	"strings"
	"time"
)

type State struct {
	Available          bool    `json:"available"`
	Provider           string  `json:"provider"` // spotify | apple_music | none
	PermissionRequired bool    `json:"permissionRequired"`
	Playing            bool    `json:"playing"`
	Title              string  `json:"title"`
	Artist             string  `json:"artist"`
	Album              string  `json:"album"`
	PositionSec        float64 `json:"positionSec"`
	DurationSec        float64 `json:"durationSec"`
	VolumePct          int     `json:"volumePct"`
	Shuffle            bool    `json:"shuffle"`
	Repeat             bool    `json:"repeat"`
	Error              string  `json:"error,omitempty"`
}

func runOSA(script string) (string, error) {
	ctx, cancel := context.WithTimeout(context.Background(), 1500*time.Millisecond)
	defer cancel()
	out, err := exec.CommandContext(ctx, "/usr/bin/osascript", "-e", script).CombinedOutput()
	return strings.TrimSpace(string(out)), err
}

func isAppRunning(name string) bool {
	out, err := runOSA(`application "` + name + `" is running`)
	return err == nil && out == "true"
}

func QueryActive() State {
	if isAppRunning("Spotify") {
		script := `tell application "Spotify"
set ps to player state as string
if ps is "stopped" then return "stopped"
set t to name of current track
set a to artist of current track
set al to album of current track
set pos to player position
set dur to (duration of current track) / 1000
set vol to sound volume
set sh to shuffling
set rp to repeating
return ps & "|||" & t & "|||" & a & "|||" & al & "|||" & pos & "|||" & dur & "|||" & vol & "|||" & sh & "|||" & rp
end tell`
		return parseResult("spotify", script)
	}
	if isAppRunning("Music") {
		script := `tell application "Music"
set ps to player state as string
if ps is "stopped" then return "stopped"
set t to name of current track
set a to artist of current track
set al to album of current track
set pos to player position
set dur to duration of current track
set vol to sound volume
set sh to shuffle enabled
set rp to (song repeat is not off)
return ps & "|||" & t & "|||" & a & "|||" & al & "|||" & pos & "|||" & dur & "|||" & vol & "|||" & sh & "|||" & rp
end tell`
		return parseResult("apple_music", script)
	}
	return State{Available: false, Provider: "none"}
}

func parseResult(provider, script string) State {
	out, err := runOSA(script)
	if err != nil {
		perm := strings.Contains(out, "-1743") || strings.Contains(strings.ToLower(out), "not authorized")
		return State{Available: false, Provider: provider, PermissionRequired: perm, Error: out}
	}
	if out == "stopped" || out == "" {
		return State{Available: true, Provider: provider, Playing: false}
	}
	parts := strings.Split(out, "|||")
	if len(parts) < 9 {
		return State{Available: false, Provider: provider, Error: "unexpected metadata format"}
	}
	pos, _ := strconv.ParseFloat(parts[4], 64)
	dur, _ := strconv.ParseFloat(parts[5], 64)
	vol, _ := strconv.Atoi(parts[6])
	return State{
		Available:   true,
		Provider:    provider,
		Playing:     parts[0] == "playing",
		Title:       parts[1],
		Artist:      parts[2],
		Album:       parts[3],
		PositionSec: pos,
		DurationSec: dur,
		VolumePct:   vol,
		Shuffle:     parts[7] == "true",
		Repeat:      parts[8] == "true",
	}
}

func Command(provider, cmd string) error {
	app := "Music"
	if provider == "spotify" || (provider == "" && isAppRunning("Spotify")) {
		app = "Spotify"
	}
	var verb string
	switch cmd {
	case "play_pause":
		verb = "playpause"
	case "play":
		verb = "play"
	case "pause":
		verb = "pause"
	case "next":
		verb = "next track"
	case "prev":
		verb = "previous track"
	default:
		return nil
	}
	_, err := runOSA(`tell application "` + app + `" to ` + verb)
	return err
}
