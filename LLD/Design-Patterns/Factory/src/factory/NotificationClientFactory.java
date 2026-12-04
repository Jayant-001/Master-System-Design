package factory;

import clients.NotificationClient;
import model.User;

/**
 * Abstraction that services depend on instead of the concrete {@link NotificationFactory}.
 * <ul>
 *   <li>Prod: {@link NotificationFactory} (real vendor clients, routing rules).</li>
 *   <li>Tests: a fake, which can be a lambda since this is a one-method interface:
 *       {@code user -> fakeClient}.</li>
 * </ul>
 * Without this interface, a test would have to build the real factory,
 * and in the real world that means real Twilio/MSG91 clients.
 */
public interface NotificationClientFactory {

    NotificationClient createNotificationClient(User user);
}
