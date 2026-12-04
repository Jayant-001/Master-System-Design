# Strategy Pattern — Route Navigator

> Put each algorithm in its own class behind one interface so they can be swapped.
> **Context keeps the stable workflow. Strategy holds the part that varies.**

## Roles

| Role | Class | Job |
|---|---|---|
| Strategy | [RouteStrategy](src/strategy/RouteStrategy.java) | Contract for the varying algorithm |
| Concrete Strategy | [RoadStrategy](src/strategy/RoadStrategy.java), [WalkingStrategy](src/strategy/WalkingStrategy.java) | One algorithm each |
| Context | [Navigator](src/context/Navigator.java) | Holds a strategy, runs the stable workflow, delegates the varying step |
| Client | [App](src/App.java) | Picks the strategy, talks only to the Context |

### Class diagram

```
                    App  «Client»
                     │ creates a concrete strategy, injects it, calls buildRoute()
                     ▼
┌────────────────────────────────────────┐
│ Navigator  «Context»                   │
├────────────────────────────────────────┤
│ - strategy : RouteStrategy             │
│ + Navigator(strategy)                  │
│ + setRouteStrategy(strategy)           │
│ + buildRoute(src, dst)                 │
└────────────────────┬───────────────────┘
                     │ has-a, delegates buildRoute()
                     ▼
┌────────────────────────────────────────┐
│ «interface» RouteStrategy  «Strategy»  │
├────────────────────────────────────────┤
│ + buildRoute(src, dst)                 │
└────────────────────▲───────────────────┘
                     │ implements
                     ├── RoadStrategy       «Concrete Strategy»
                     └── WalkingStrategy    «Concrete Strategy»
```

### Runtime flow

```
App ──> new Navigator(new RoadStrategy())
App ──> navigator.buildRoute(src, dst) ──> Navigator ──> RoadStrategy.buildRoute()

App ──> navigator.setRouteStrategy(new WalkingStrategy())      // runtime swap, e.g. Walk button

App ──> navigator.buildRoute(src, dst) ──> Navigator ──> WalkingStrategy.buildRoute()
                                           (Navigator code unchanged)
```

## Why a Context (and not calling `RoadStrategy` directly)?

Runtime swapping is **not** the reason. `RouteStrategy s = new WalkingStrategy();` swaps too.

1. **Shared logic in one place.** Validate, history, render and ETA are the same for every mode. They live in `Navigator` instead of being repeated in every caller.
2. **Callers don't know the mode.** The Walk button sets the strategy once. The map, share and ETA screens just call `navigator.buildRoute(...)`.
3. **No if/else in the core.** `Navigator` has no `if (mode == WALK)`. A new mode is a new class, and `Navigator` stays untouched (Open/Closed).

> A Context that only forwards the call (like this demo) looks pointless. Its value shows once it has its own work. See the comments in `Navigator.buildRoute`.

## Choosing vs using

- **Choosing** a strategy is done by the client, a factory or a registry.
- **Using** it is done by the Context.
- Keep the two separate. Flow: `button → Mode → registry → strategy → navigator.setRouteStrategy(...)`

```java
Map<Mode, RouteStrategy> registry = Map.of(
        Mode.ROAD, new RoadStrategy(),
        Mode.WALK, new WalkingStrategy());

navigator.setRouteStrategy(registry.get(mode));
```

## Keen points

- **Composition over inheritance.** Behavior is passed in (has-a), not subclassed. Avoid `RoadNavigator extends Navigator`.
- **Stateless strategies are reusable.** Create each once and share it (registry, enum, Spring singleton).
- **A one-method interface is a functional interface,** so lambdas work: `navigator.setRouteStrategy((s, d) -> "bike route");`. `Comparator` is the JDK's classic Strategy.
- **Fail fast or default.** Null-check in the constructor and setter, or use a default (Null Object) strategy.
- **Thread safety.** The setter on a *shared* Context changes the strategy for every caller. Prefer one Context per user or request, or make it immutable (constructor only) and create a new Context to switch.
- **Stable signature.** Pass a request object (`RouteRequest{src, dst, avoidTolls, departAt}`) instead of a growing parameter list. Return a rich type (`Route`), not `String`.
- **Don't overuse it.** For two algorithms that never change, a plain `if` is fine.

## Strategy vs look-alikes

| Pattern | Difference |
|---|---|
| State | States switch *themselves* based on internal state. A Strategy is picked by the *client*. |
| Template Method | Varies steps through *inheritance* (compile time). Strategy uses *composition* (runtime). |
| Factory | A Factory *creates* objects. A Strategy *is* the behavior. Often used together. |
| Command | A Command is a *request* (what to do, can be queued or undone). A Strategy is *how* to do one task. |

## Real-world use

| Domain | Context | Strategies |
|---|---|---|
| Payments | `CheckoutService` | Card, UPI, Wallet, NetBanking |
| Pricing | `PriceCalculator` | Coupon, member price, festive sale, surge |
| Rate limiting | `RateLimiter` | Token bucket, leaky bucket, sliding window |
| Load balancing | `LoadBalancer` | Round robin, least connections, consistent hashing |
| Cache eviction | `Cache` | LRU, LFU, FIFO |
| Retry | `RetryExecutor` | Fixed delay, exponential backoff, jitter |
| Notifications | `Notifier` | Email, SMS, Push |

**Ways to extend:**
- **Spring auto-registry.** Inject `Map<String, RouteStrategy>` (bean name → bean). A new strategy is a new `@Component`, with no wiring changes.
- **Config-driven selection.** Read the strategy name from config, a feature flag or an A/B experiment.
- **Decorate strategies.** `CachingRouteStrategy` or `LoggingRouteStrategy` can wrap any strategy (Decorator).
- **Fallback chain.** Try `TrafficAwareStrategy` first and fall back to `RoadStrategy` if it fails.

## Interview one-liner

> "The Context keeps the stable workflow, the Strategy holds the part that varies, and clients depend only on the Context. Adding an algorithm means adding a class, not editing one."

## Run

```bash
javac -d bin $(find src -name '*.java') && java -cp bin App
```
