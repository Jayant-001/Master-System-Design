package service;

import factory.NotificationClientFactory;
import model.Message;
import model.User;

/**
 * A caller of the factory. This is where the pattern pays off:
 * <ul>
 *   <li>No vendor imports (Twilio, MSG91, FCM...), no routing if/else, no config.</li>
 *   <li>Adding WhatsApp or a new vendor does not touch this class.</li>
 *   <li>The factory comes in through the constructor (DI), so tests can pass a fake.</li>
 * </ul>
 */
public class OrderService {

    private final NotificationClientFactory notificationFactory;

    public OrderService(NotificationClientFactory notificationFactory) {
        this.notificationFactory = notificationFactory;
    }

    public void onOrderPlaced(User user, String orderId) {
        // saveOrder(orderId);                          // order logic, out of scope
        // Message message = templates.render(Event.ORDER_PLACED, order);
        Message message = new Message("Order placed", "Your order " + orderId + " is confirmed");

        notificationFactory.createNotificationClient(user).send(user, message);
    }
}
