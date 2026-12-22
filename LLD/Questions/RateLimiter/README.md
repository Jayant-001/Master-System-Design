# Rate Limiter

Implement a per-client rate limiter in 4 ways. Each class implements:

```java
interface RateLimiter {
    boolean isAllowed(String clientId, long timestamp);   // true = allow, false = reject
}
```

## Rules (all algorithms)

- **Limit: 3 requests per 60 seconds**, per client. Clients don't affect each other.
- `timestamp` is in **seconds**. It never decreases, and the same value can repeat.
- A **rejected** request is not counted or stored.
- Every test case uses a new limiter instance.

```
Fixed window:    [0 ──────────── 60)[60 ─────────── 120)[120 ...     window id = t / 60
Sliding window:              (t-60 ──────────── t]                    moves with every request
```

## Algorithms

| # | Class | Rule |
|---|---|---|
| 1 | `FixedWindowCounter` | Window id = `t / 60`. Allow if the client's count in this window is `< 3`. |
| 2 | `SlidingWindowLog` | Store the timestamps of allowed requests. Window is `(t-60, t]`, so a request from **exactly 60s ago no longer counts**. Allow if the count in the window is `< 3`. |
| 3 | `SlidingWindowCounter` | Keep a count per fixed window (like #1). `prev` = count in window `t/60 - 1` (0 if none), `curr` = count in the current window, `elapsed = t % 60`. Allow if `prev * (60 - elapsed) + curr * 60 < 3 * 60` (integer math, no doubles). |
| 4 | `TokenBucket` | Capacity 3, full on the client's first request (`lastRefill = t`). On each request: `n = (t - lastRefill) / 20`, `tokens = min(3, tokens + n)`, `lastRefill += n * 20` (leftover time carries over). Allow and take 1 token if `tokens > 0`. |

> Leaky Bucket used as a meter gives the same answers as Token Bucket. Its queue form delays requests instead of rejecting them, so it doesn't fit `isAllowed`.

## Example

```
calls     a@50  a@55  a@59  a@60  a@61  a@62
fixed     T     T     T     T     T     T      a@60 starts window [60,120): 6 requests in 12s
log       T     T     T     F     F     F      window (0,60] still holds 50, 55, 59
counter   T     T     T     F     T     F      at 61: 3·59 + 0·60 = 177 < 180, so allowed
token     T     T     T     F     F     F      bucket empty at 59; next token at 70
```

## Run

Needs JDK 22 or newer. It runs the source directly: no `javac`, no `bin/`, no libraries.

```bash
cd Master-System-Design/LLD/Questions/RateLimiter

java src/App.java               # all algorithms, your output only
java src/App.java -e            # + expected output, ✅/❌ per case, score
java src/App.java log           # one algorithm: fixed | log | counter | token
java src/App.java log -e 6      # one case
```

| Output | Meaning |
|---|---|
| `T` / `F` | allowed / rejected |
| `^` | your answer differs from expected here |
| `⏳` | the class still throws `UnsupportedOperationException("TODO")` |
| `💥` | your code threw an exception (shown with the call that caused it) |

## Files

| File | What |
|---|---|
| [src/strategy/](src/strategy/) | Your solutions. Edit these. |
| [src/App.java](src/App.java) | 12 test cases and the runner. Add your own cases at the end of `CASES`. |

## Notes

# 1. Fixed Window Counter
We will store a map `client_id -> (counter, window_start_time)` to a map
Redis object example: "alice:12:00:00" -> 100
for simplicity we will use 6 digits number to represent a time.
12:00:00 = 120000
