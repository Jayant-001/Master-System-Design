package clock

import "sync"

type Timestamp struct {
	Time uint64 // Lamport time of the event
	Node string // which node made it, used only to break ties
}

type Lamport struct {
	mu   sync.Mutex
	time uint64
	node string		// this clock's node name, used by Stamp
}

// Create a new Clock
func NewLamport(node string) *Lamport {
	return &Lamport{
		time: 0,
		node: node,
	}
}

// local event or send: move forward, return new time
func (c *Lamport) Tick() uint64 {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.time++
	return c.time
}

// message received: apply the max rule, return new time
func (c *Lamport) Receive(remote uint64) uint64 {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.time = max(remote, c.time) + 1
	return c.time
}

// read the current time without changing it
func (c *Lamport) Now() uint64 {
	c.mu.Lock()
	defer c.mu.Unlock()
	return c.time
}

// compare Time first; if equal, compare Node
func (a Timestamp) Less(b Timestamp) bool {
	if a.Time != b.Time {
		return a.Time < b.Time
	}
	return a.Node < b.Node
}

// Stamp = Tick + put this node's name on it. Use it for every new event.
func (c *Lamport) Stamp() Timestamp {
	time := c.Tick()
	return Timestamp{ Time: time, Node: c.node }
}