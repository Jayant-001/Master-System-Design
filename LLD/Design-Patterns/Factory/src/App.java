import factory.NotificationFactory;
import model.User;
import service.OrderService;

/**
 * Composition root: the only place that knows the concrete factory.
 * Prod wires the real NotificationFactory; OrderServiceTest wires a fake.
 */
public class App {
    public static void main(String[] args) throws Exception {
        NotificationFactory factory = new NotificationFactory("cfg");   // built once at startup
        OrderService orderService = new OrderService(factory);

        orderService.onOrderPlaced(new User("ios", "sms"), "ORD-1");     // routed to Msg91
        orderService.onOrderPlaced(new User("android", "sms"), "ORD-2"); // routed to Twilio
    }
}
