package clients;

import model.Message;
import model.User;

public interface NotificationClient {
    
    void send(User user, Message message);
}
