package clock

import (
	"sync"
	"testing"
)

func TestLamportBasic(t *testing.T) {
	c := NewLamport("node-1")

	if got := c.Tick(); got != 1 {
		t.Fatalf("Tick() = %d, want 1", got)
	}
	if got := c.Receive(10); got != 11 {
		t.Fatalf("Receive(10) = %d, want 11", got)
	}
	if got := c.Receive(3); got != 12 {
		t.Fatalf("Receive(3) = %d, want 12", got)
	}
	if got := c.Now(); got != 12 {
		t.Fatalf("Now() = %d, want 12", got)
	}
}

func TestLamportConcurrent(t *testing.T) {
	c := NewLamport("node-a")
	var wg sync.WaitGroup

	// Spawn multiple goroutines hammering Tick, Receive, and Now together
	for g := 0; g < 10; g++ {
		wg.Add(1)
		go func(id uint64) {
			defer wg.Done()
			for i := 0; i < 100; i++ {
				c.Tick()
				c.Receive(id*10 + uint64(i))
				_ = c.Now()
			}
		}(uint64(g))
	}

	wg.Wait()
}

// Replays the three-machine diagram. Messages: e2 → f2, f3 → g3.
//
//	P1:  e1 ── e2 ────────────── e3
//	P2:  f1 ──────── f2 ── f3
//	P3:  g1 ── g2 ──────────────────── g3
func TestLamportThreeMachines(t *testing.T) {
	p1, p2, p3 := NewLamport("p1"), NewLamport("p2"), NewLamport("p3")

	e1 := p1.Tick()
	e2 := p1.Tick() // send to P2
	f1 := p2.Tick()
	f2 := p2.Receive(e2)
	e3 := p1.Tick()
	f3 := p2.Tick() // send to P3
	g1 := p3.Tick()
	g2 := p3.Tick()
	g3 := p3.Receive(f3)

	events := []struct {
		name      string
		got, want uint64
	}{
		{"e1", e1, 1}, {"e2", e2, 2}, {"e3", e3, 3},
		{"f1", f1, 1}, {"f2", f2, 3}, {"f3", f3, 4},
		{"g1", g1, 1}, {"g2", g2, 2}, {"g3", g3, 5},
	}
	for _, e := range events {
		if e.got != e.want {
			t.Errorf("%s = %d, want %d", e.name, e.got, e.want)
		}
	}
}

func TestTimestampLess(t *testing.T) {
	tests := []struct {
		name string
		a, b Timestamp
		want bool
	}{
		{"same time, node breaks the tie", Timestamp{1, "alice"}, Timestamp{1, "bob"}, true},
		{"time decides before node", Timestamp{2, "alice"}, Timestamp{1, "bob"}, false},
		{"equal is not less", Timestamp{1, "alice"}, Timestamp{1, "alice"}, false},
	}
	for _, tt := range tests {
		if got := tt.a.Less(tt.b); got != tt.want {
			t.Errorf("%s: %v.Less(%v) = %v, want %v", tt.name, tt.a, tt.b, got, tt.want)
		}
	}
}

func TestStamp(t *testing.T) {
	c := NewLamport("alice")
	c.Receive(4) // clock is now 5

	if got, want := c.Stamp(), (Timestamp{6, "alice"}); got != want {
		t.Errorf("Stamp() = %v, want %v", got, want)
	}
}