package client.websocket;

import com.google.gson.Gson;
import websocket.messages.*;


import jakarta.websocket.*;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

public class WebSocketFacade extends Endpoint
{
    Session session;
    ServerMessageObserver serverMessageObserver;

    public WebSocketFacade(String url, ServerMessageObserver serverMessageObserver)
    {
        try
        {
            url = url.replace("http","ws");
            URI socketURI = new URI(url + "/ws");
            this.serverMessageObserver = serverMessageObserver;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            this.session.addMessageHandler(new MessageHandler.Whole<String>()
            {
                @Override
                public void onMessage(String message)
                {
                    ServerMessage serverMessage = new Gson().fromJson(message,ServerMessage.class);
                    switch(serverMessage.getServerMessageType())
                    {
                        case ERROR ->
                        {
                            ErrorMessage errorMessage = new Gson().fromJson(message, ErrorMessage.class);
                            serverMessageObserver.notify(errorMessage);
                        }
                        case LOAD_GAME ->
                        {
                            GameMessage gameMessage = new Gson().fromJson(message, GameMessage.class);
                            serverMessageObserver.notify(gameMessage);
                        }
                        case NOTIFICATION ->
                        {
                            NotificationMessage notificationMessage = new Gson().fromJson(message, NotificationMessage.class);
                            serverMessageObserver.notify(notificationMessage);
                        }
                        default ->
                        {
                            throw new RuntimeException("onMessage of WebSocketFacade did not receive a message type. ;(");
                        }
                    }

                }
            });
        } catch (URISyntaxException | DeploymentException | IOException e)
        {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {}

    //public void connect
    //public void leave
}
