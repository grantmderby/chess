package client.websocket;
import websocket.messages.*;

public interface ServerMessageObserver
{
    void notify(ServerMessage message);
}
