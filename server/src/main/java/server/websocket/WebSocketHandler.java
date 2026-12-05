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
    UserService userService;
    GameService gameService;
    ClearService clearService;

    public WebSocketHandler(UserService userService, GameService gameService, ClearService clearService)
    {
        this.userService = userService;
        this.gameService = gameService;
        this.clearService = clearService;
    }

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

            var authToken = action.getAuthToken();
            var gameID = action.getGameID();
            var session = ctx.session;

            switch(action.getCommandType())
            {
                case CONNECT -> connect(authToken,gameID,session);
                case MAKE_MOVE -> System.out.println("Make_Move");
                case LEAVE -> disconnect(gameID,session);
                case RESIGN -> System.out.println("Resign");
                default -> throw new IOException();
            }
        }
        catch (IOException e)
        {
            e.printStackTrace();
            ctx.send(e.getMessage());
        }
        catch (Exception e)
        {
            e.printStackTrace();
            ctx.send(e.getMessage());
        }
        ctx.send(ctx.message());
    }

    @Override
    public void handleClose(WsCloseContext ctx)
    {
        System.out.println("Websocket closed");
    }

    private void connect(String authToken, int gameID, Session session) throws UnauthorizedException, DataAccessException, BadRequestException, IOException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        connections.add(gameID,session);
        connections.broadcast(gameID,session);
    }

    private void disconnect(int gameID, Session session) throws BadRequestException, DataAccessException, IOException
    {
        gameService.verifyGameID(gameID);
        connections.broadcast(gameID,session);
        connections.remove(gameID, session);
    }

}
