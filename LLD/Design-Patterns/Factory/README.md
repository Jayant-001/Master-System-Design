# Factory Pattern — Notification Service

> Hide **which concrete class** the caller gets.
> Callers ask for "a notification client for this user". **The factory owns selecting and building it.**

## Problem it solves

Before this, every service (Order, Delivery, Payment) had:
- the same if/else on channel and vendor, copy-pasted
- imports of every vendor SDK, plus their config
- a `new` client for every message
- no way to test without calling the real Twilio

After: `factory.createNotificationClient(user).send(user, message)`

## Roles

| Role | Class | Job |
|---|---|---|
| Product | [NotificationClient](src/clients/NotificationClient.java) | `send(User, Message)` |
| Concrete Products | [Msg91SmsNotification](src/clients/Msg91SmsNotification.java), [TwilioSmsNotification](src/clients/TwilioSmsNotification.java), [PushNotification](src/clients/PushNotification.java), [EmailNotification](src/clients/EmailNotification.java) | One vendor each; stateless |
| Factory interface | [NotificationClientFactory](src/factory/NotificationClientFactory.java) | What services depend on; can be faked |
| Factory impl | [NotificationFactory](src/factory/NotificationFactory.java) | Builds every client once; picks one per user |
| Client | [OrderService](src/service/OrderService.java) | Uses the factory; knows no vendor |
| Composition root | [App](src/App.java) | Wires the real factory (the test wires a fake) |

### Class diagram

```
                         App  «composition root»
                          │ builds NotificationFactory(cfg) once, injects it
                          ▼
┌──────────────────────────────────────────────────┐
│ OrderService  «Client»                           │
├──────────────────────────────────────────────────┤
│ - factory : NotificationClientFactory            │
│ + onOrderPlaced(user, orderId)                   │
│     factory.createNotificationClient(user)       │
│            .send(user, message)                  │
└─────────────────────────┬────────────────────────┘
                          │ depends on the interface only
                          ▼
┌──────────────────────────────────────────────────┐
│ «interface» NotificationClientFactory            │
├──────────────────────────────────────────────────┤
│ + createNotificationClient(user)                 │
└─────────────────────────▲────────────────────────┘
                          │ implements
┌─────────────────────────┴────────────────────────┐
│ NotificationFactory  «Factory»                   │
├──────────────────────────────────────────────────┤
│ - clients : Map<String, NotificationClient>      │
│ + NotificationFactory(cfg)       builds all once │
│ + createNotificationClient(user)  picks one      │
└─────────────────────────┬────────────────────────┘
                          │ creates once at startup, returns one per user
                          ▼
┌──────────────────────────────────────────────────┐
│ «interface» NotificationClient  «Product»        │
├──────────────────────────────────────────────────┤
│ + send(user, message)                            │
└─────────────────────────▲────────────────────────┘
                          │ implements  «Concrete Products», stateless, shared
                          ├── Msg91SmsNotification     SMS, iOS
                          ├── TwilioSmsNotification    SMS, others
                          ├── PushNotification
                          └── EmailNotification
```

### Runtime flow

```
STARTUP (once)
  App ──> new NotificationFactory(cfg) ──> builds Msg91, Twilio, Push, Email (one each)
  App ──> new OrderService(factory)

PER REQUEST (millions of times)
  OrderService.onOrderPlaced(user, orderId)
    ├─> factory.createNotificationClient(user)   picks an existing instance by user, no `new`
    └─> client.send(user, message)               user's phone / device token read here

TEST
  new OrderService(user -> fakeClient)           no real factory, no network
```

## The key idea: two kinds of data

| Data | Same for all users? | Known when | Goes into |
|---|---|---|---|
| Vendor config (keys, hosts) | Yes | Startup | Factory **constructor**, to build the clients |
| User data (device, channel, phone) | No | Each request | Factory **method** (to pick) and `send()` |

So there is **one instance per vendor, shared by all users**. The factory *picks* an instance for each request and doesn't build a new one.

## Keen points

- **A factory's job is to hide which concrete class you get.** Building a new object vs returning a cached one is an internal detail (compare `Integer.valueOf`, `List.of`).
- **Shared instances must be stateless.** Per-message data goes only in method parameters, never in fields.
- **A new vendor gets a new class,** not a private method in an existing class, because each vendor has its own SDK, config and errors, and should be testable on its own. Private methods are fine for small differences within the same vendor.
- **Routing lives in the factory.** Products know nothing about how they get picked.
- **Base the interface on the domain** (`send(User, Message)`), not on every channel's parameters combined (`title = null for SMS` is a smell).
- **Config is set at construction, not at call time.** Callers never see config.
- **Services depend on the factory interface,** so tests can pass a fake. A one-method interface means a lambda works: `user -> fakeClient`. Only the composition root knows the concrete factory.
- **The `switch`/`if` in the factory** is the single place that changes when a type is added. That's accepted for a Simple Factory. For full Open/Closed, use a registry (`Map<Channel, NotificationClient>`) filled from config, Spring beans, or self-registration.

## Simple Factory vs Factory Method vs Abstract Factory

| | Simple Factory (this project) | Factory Method | Abstract Factory |
|---|---|---|---|
| Shape | One class with a create method | Abstract creator with `createX()` that subclasses override | Interface that builds a **family** of related products |
| Who decides | A conditional inside the factory | A subclass | Which factory implementation was chosen |
| Use when | Picking one of N types by input | A base class has a fixed workflow and subclasses vary the product | Products must match each other (same region, theme or vendor) |
| GoF pattern? | No, it's an idiom | Yes | Yes |

### Factory Method sketch

```java
abstract class NotificationWorkflow {
    public final void notify(User user, Message msg) {
        // rendered = templates.render(msg);         // shared
        // rateLimiter.check(user);                  // shared
        createClient(user).send(user, msg);          // varies: the subclass decides
        // deliveryLog.record(user, msg);            // shared
    }

    protected abstract NotificationClient createClient(User user);   // <- the factory method
}

class SmsWorkflow extends NotificationWorkflow {
    // msg91, twilio built once in the constructor
    protected NotificationClient createClient(User user) {
        return user.getDevice().equals("ios") ? msg91 : twilio;
    }
}
```

```
┌──────────────────────────────────────────────┐
│ NotificationWorkflow  «abstract Creator»     │
├──────────────────────────────────────────────┤
│ + notify(user, msg)    final workflow        │
│ # createClient(user)   ← factory method      │
└───────────────────────▲──────────────────────┘
                        │ extends  «Concrete Creators» override createClient()
                        ├── SmsWorkflow     createClient() → Msg91 / Twilio
                        └── PushWorkflow    createClient() → PushNotification
  Products = NotificationClient implementations
```

- **Factory Method vs Strategy:** Strategy *injects* behavior (composition, can swap at runtime). Factory Method has a *subclass override* creation (inheritance, fixed per subclass).
- Factory Method is the creational version of Template Method.

## Factory vs look-alikes

| Pattern | Difference |
|---|---|
| Strategy | A factory *chooses or builds* an object; a strategy *is* the behavior. They're often used together: each `NotificationClient` here is effectively a strategy, and the factory picks it. |
| Builder | A factory picks *which* class; a builder assembles *one complex* object step by step. |
| Singleton | A factory can return shared instances, but doesn't force a type to have only one. |

## Real-world use

| Where | What the factory picks |
|---|---|
| Payments | Gateway by country or merchant (Razorpay, Stripe, PayPal) |
| Storage | S3, GCS or Azure Blob client, by config |
| Parsers | JSON, XML or CSV parser, by content type |
| JDBC | `DriverManager.getConnection(url)` picks the driver by URL scheme |
| JDK | `Calendar.getInstance()`, `NumberFormat.getInstance(locale)`, `List.of`, `Integer.valueOf` |
| Logging | `LoggerFactory.getLogger(...)` (SLF4J) |
| Spring | `BeanFactory`, `@Bean` methods |

## Interview Q&A

- **"The factory doesn't call `new` per request. Is it still a factory?"** Yes. It hides which class you get, and caching is an internal detail.
- **"Doesn't the `switch` violate Open/Closed?"** It's the single place that changes, which is accepted. For full Open/Closed, fill a registry from outside the factory.
- **"How do you test a service that uses the factory?"** Make it depend on the factory interface and pass in a fake (see [OrderServiceTest](test/service/OrderServiceTest.java)).
- **"Where should the concrete factory be referenced?"** Only in the composition root (`App` or Spring config).

## Interview one-liner

> "A factory owns which concrete class you get and how it's built. Callers depend on the interface, so new types and vendors don't spread changes into callers, and tests can swap in fakes."

## Run

```bash
javac -d bin $(find src test -name '*.java')
java -cp bin App
java -cp bin service.OrderServiceTest
```


# Abstract Factory Pattern — Notification Service

> Build a **family of related products** that must be used together.
> Pick the family once; every product comes from it, so families **can't mix**.

## Problem

One deployment per region. Each region must use **its own vendor family** (data residency, India's DLT rules, one billing account per region). `OrderService` sends SMS, WhatsApp and Email for every order.

| Region | SMS | WhatsApp | Email |
|---|---|---|---|
| India | MSG91 | Gupshup | Netcore |
| US | Twilio | Twilio | SendGrid |

**Without the pattern:**

```
deployment: region = IN
OrderService.onOrderPlaced(user)
  ├── SMS       ──> new Msg91SmsClient()         ✅ India vendor
  ├── WhatsApp  ──> new TwilioWhatsappClient()   ❌ US vendor in India → compliance bug
  └── Email     ──> new NetcoreEmailClient()     ✅ India vendor
        ▲
        each `new` is picked separately, so nothing stops a mix
```

**Goals:** pick the region once at startup · make mixing impossible · a new region means new classes only

## Solution

### Class diagram

```
                         App  «composition root»
                          │ reads region from config, once at startup
                          ▼
              RegionFactoryProvider.getFactory(region)    ← the ONLY place that checks region
                          │ returns one family
                          ▼
┌──────────────────────────────────────────────────┐
│ «interface» NotificationClientFactory            │
│ «Abstract Factory»                               │
├──────────────────────────────────────────────────┤
│ + getSmsClient()      : SmsClient                │
│ + getWhatsappClient() : WhatsappClient           │
│ + getEmailClient()    : EmailClient              │
└─────────────────────────▲────────────────────────┘
                          │ implements  «Concrete Factories»
                          ├── IndiaNotificationClientFactory
                          │       creates Msg91SmsClient, GupshupWhatsappClient, NetcoreEmailClient
                          └── USNotificationClientFactory
                                  creates TwilioSmsClient, TwilioWhatsappClient, SendGridEmailClient
```

### Families grid

| Factory (family) | `SmsClient` | `WhatsappClient` | `EmailClient` |
|---|---|---|---|
| IndiaNotificationClientFactory | Msg91SmsClient | GupshupWhatsappClient | NetcoreEmailClient |
| USNotificationClientFactory | TwilioSmsClient | TwilioWhatsappClient | SendGridEmailClient |

```
New region  = new ROW     → new factory + its clients, nothing else changes      ✅ easy
New channel = new COLUMN  → new interface + edit EVERY factory                   ❌ weak spot
```

### Runtime flow

```
STARTUP (once)
  App ──> RegionFactoryProvider.getFactory("IN") ──> IndiaNotificationClientFactory
  App ──> new OrderService(factory)

PER REQUEST
  OrderService.onOrderPlaced(user, order)
    ├─> factory.getSmsClient().send(...)          all three come from the SAME family,
    ├─> factory.getWhatsappClient().send(...)     so India and US vendors can never mix
    └─> factory.getEmailClient().send(...)
```

### Pseudo-code

```
interface SmsClient {send sms}            // Msg91SmsClient, TwilioSmsClient implement it
interface WhatsappClient {send message}   // GupshupWhatsappClient, TwilioWhatsappClient implement it
interface EmailClient {send email}        // NetcoreEmailClient, SendGridEmailClient implement it

interface NotificationClientFactory (getSmsClient, getWhatsappClient, getEmailClient)

class IndiaNotificationClientFactory implements NotificationClientFactory
 - list all indian notification clients
class USNotificationClientFactory implements NotificationClientFactory
 - list all us notification clients

class RegionFactoryProvider (static getFactory(String region) -> return factory based on region)
 - the only place that checks region; the abstract factory never knows its subclasses

---- main ----
NotificationClientFactory factory = RegionFactoryProvider.getFactory("india") // pass region on startup

SmsClient smsClient = factory.getSmsClient()
WhatsappClient whatsappClient = factory.getWhatsappClient();
EmailClient emailClient = factory.getEmailClient()

smsClient.send(user, message) // usage

// if you want user's config based on client then just like factory we can send userConfig in method to get a specific client like `factory.getSmsClient(user)`
// to add a new region we have to create a new factory and notification clients
```

### Interview Q&A

| Question | Answer |
|---|---|
| Why not `static getFactory(region)` in the abstract factory? | The base type would know every subclass. Keep choosing (provider) separate from using (factory). |
| Abstract Factory or Simple Factory? | Use Abstract Factory when several products must match; use Simple Factory to pick one product by input. |
| How does it relate to Factory Method? | Each `getXClient()` is a factory method; an Abstract Factory groups the ones that belong together. |
| Per-user choice inside a region? | `getSmsClient(user)` puts a Simple Factory inside the Abstract Factory. |
