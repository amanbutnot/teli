package actions

import "testing"

func TestActionEngineUnknownDisabledAndEcho(t *testing.T) {
	e := NewEngine(nil, nil)
	e.path = t.TempDir() + "/actions.json"

	res := e.Execute("r1", "dockpanel.test.echo", map[string]string{"text": "hi"})
	if !res.OK || res.Message != "Echo: hi" {
		t.Fatalf("unexpected echo result: %+v", res)
	}
	bad := e.Execute("r2", "does.not.exist", nil)
	if bad.OK || bad.Status != StatusFailed {
		t.Fatalf("expected failure for unknown action, got %+v", bad)
	}
	_ = e.UpsertAction(ActionDef{ID: "custom.off", Name: "Off", Type: TypeTest, Enabled: false})
	dis := e.Execute("r3", "custom.off", nil)
	if dis.OK || dis.Status != StatusDisabled {
		t.Fatalf("expected disabled status, got %+v", dis)
	}
}

func TestMacroRecursiveGuard(t *testing.T) {
	e := NewEngine(nil, nil)
	res := e.executeMacro("m1", "macro.dev_workspace", 1)
	if res.OK {
		t.Fatalf("expected recursive macro to be blocked")
	}
}
