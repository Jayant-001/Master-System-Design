package factory;

import java.util.HashMap;
import java.util.Map;

import clients.EmailNotification;
import clients.NotificationClient;
import clients.PushNotification;
import clients.TwilioSmsNotification;
import model.User;
import clients.Msg91SmsNotification;

public class NotificationFactory implements NotificationClientFactory {

    Map<String, NotificationClient> clients = new HashMap<>();
    
    public NotificationFactory(String cfg) {
        clients.put("twilio-sms", new TwilioSmsNotification(cfg));
        clients.put("msg91-sms", new Msg91SmsNotification(cfg));
        clients.put("push", new PushNotification(cfg));
        // TODO: Build SmtpEmailClient instance from cfg and pass to EmailNotificationClient
        clients.put("email", new EmailNotification(cfg));
    }

    @Override
    public NotificationClient createNotificationClient(User user) {

        if(user.getNotificationType().equals("sms")) {
            if(user.getDevice().equals("ios")) return clients.get("msg91-sms");
            return clients.get("twilio-sms");
        }

        NotificationClient client = clients.get(user.getNotificationType());
        if(client == null) {
            throw new IllegalArgumentException("Unsupported notification type: " + user.getNotificationType());
        }
        return client;
    }
}
