package clients;

import model.Message;
import model.User;

public class Msg91SmsNotification implements NotificationClient {
    
    String cfg;

    public Msg91SmsNotification(String cfg) {
        this.cfg = cfg;
    }
    
    @Override 
    public void send(User user, Message message) {

        // same . send using sms client
    }
}
