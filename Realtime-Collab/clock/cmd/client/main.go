package main

import (
	"fmt"

	"github.com/Jayant-001/realtime-collab/clock"
)

func main() {
	alice := clock.NewLamport("alice")
	bob   := clock.NewLamport("bob")

	// 1. Alice edits. She gets a ticket for this edit.
	t1 := alice.Stamp()                // {1, "alice"}
	// her edit = ("Hello", t1)

	// 2. Alice sends the edit to Bob. Bob's clock learns her time.
	bob.Receive(t1.Time)               // bob: max(0, 1) + 1 = 2

	// 3. Bob edits. He gets his own ticket.
	t2 := bob.Stamp()                  // {3, "bob"}
	// his edit = ("Hi", t2)

	// 4. Any node deciding which title to keep compares the tickets:
	if t1.Less(t2) { /* keep "Hi" */ } // {1,alice} < {3,bob} → "Hi" wins


	fmt.Printf("alice time: %d; bob time: %d\n", alice.Now(), bob.Now())
	// sentAt := alice.Tick()
	// receivedAt := bob.Receive(sentAt)

	// fmt.Printf("alice sent at %d; bob received at %d\n", sentAt, receivedAt)
}
