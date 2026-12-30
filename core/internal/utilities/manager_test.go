package utilities

import "testing"

func TestFocusNotesRemindersPersistence(t *testing.T) {
	p := t.TempDir() + "/utilities.json"
	m := NewManager(p)
	f := m.FocusCommand("start", 1200)
	if !f.Running || f.FocusSec != 1200 {
		t.Fatalf("expected running focus timer, got %+v", f)
	}
	n := m.UpsertNote(Note{Title: "Check shaders", Body: "Verify Mali-T860", Pinned: true})
	r := m.UpsertReminder(Reminder{Title: "Grant AX", Done: false})
	if n.ID == "" || r.ID == "" {
		t.Fatal("expected generated IDs")
	}

	m2 := NewManager(p)
	snap := m2.Snapshot()
	if len(snap.Notes) != 1 || snap.Notes[0].Title != "Check shaders" {
		t.Fatalf("note did not persist: %+v", snap.Notes)
	}
	if len(snap.Reminders) != 1 || snap.Reminders[0].Title != "Grant AX" {
		t.Fatalf("reminder did not persist: %+v", snap.Reminders)
	}
	if !m2.DeleteNote(n.ID) || !m2.DeleteReminder(r.ID) {
		t.Fatal("expected delete to succeed")
	}
}
