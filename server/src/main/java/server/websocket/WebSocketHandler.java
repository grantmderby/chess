package server.websocket;

import com.google.gson.Gson;
import exception.*;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.UserGameCommand;
import service.*;

//import webSocketMessages.Action;
//import webSocketMessages.Notification;

import java.io.IOException;
import java.io.InvalidObjectException;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler
{
    GameService gameService;
    private final ConnectionManager connections = new ConnectionManager();

    @Override
    public void handleConnect(WsConnectContext ctx)
    {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(WsMessageContext ctx)
    {
        System.out.println("Received: " + ctx.message());
        try
        {
            UserGameCommand action = new Gson().fromJson(ctx.message(), UserGameCommand.class);
            switch(action.getCommandType())
            {
                case CONNECT -> connect(action.getAuthToken(),action.getGameID(),ctx.session);
                case MAKE_MOVE -> System.out.println("MakeMove");
                case LEAVE -> System.out.println("Leave");
                case RESIGN -> System.out.println("Resign");
                default -> throw new IOException();
            }
        } catch (IOException ex)
        {
            ex.printStackTrace();
        }
        ctx.send(ctx.message());
    }

    @Override
    public void handleClose(WsCloseContext ctx)
    {
        System.out.println("Websocket closed");
    }

    private void connect(String authToken, int gameID, Session session) throws UnauthorizedException, DataAccessException, BadRequestException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        connections.add(gameID,session);
    }

    private void disconnect(int gameID, Session session) throws BadRequestException, DataAccessException
    {
        gameService.verifyGameID(gameID);
        connections.remove(gameID, session);
    }

}
