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
                    ServerMessage notification = new Gson().fromJson(message,ServerMessage.class);
                    switch(notification.getServerMessageType())
                    {
                        case ERROR ->
                        {
                            ErrorMessage
                        }
                    }
                    serverMessageObserver.notify(notification);
                }//I feel like this'll need a switch statement
            });
        } catch (URISyntaxException | DeploymentException | IOException e)
        {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {}

    //public void connect
    //public void leave
}
