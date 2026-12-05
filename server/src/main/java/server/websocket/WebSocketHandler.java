package server.websocket;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.stream.MalformedJsonException;
import exception.*;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import model.GameData;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.UserGameCommand;
import service.*;
import websocket.messages.*;


import java.io.IOException;
import java.util.Objects;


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
                case CONNECT -> connect(authToken,gameID,session,ctx);
                case MAKE_MOVE -> System.out.println("Make_Move");
                case LEAVE -> leave(authToken,gameID,session);
                case RESIGN -> System.out.println("Resign");
                default -> throw new IOException();
            }
        }
        catch(MalformedJsonException | JsonSyntaxException e)
        {
            var errorMessage = new ErrorMessage("Error: Malformed Json. Something really blew up ;(");
            ctx.send(new Gson().toJson(errorMessage));
        }
        catch (Exception e)
        {
            e.printStackTrace();
            var errorMessage = new ErrorMessage(e.getMessage());
            ctx.send(new Gson().toJson(errorMessage));
        }
        //ctx.send(ctx.message());
    }

    @Override
    public void handleClose(WsCloseContext ctx)
    {
        connections.remove(ctx.session);
        System.out.println("Websocket closed");
    }

    private void connect(String authToken, int gameID, Session session,WsMessageContext ctx)
            throws UnauthorizedException, DataAccessException, BadRequestException, IOException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        connections.add(gameID,session);

        var username = userService.getUser(authToken);
        var game = gameService.getGame(authToken, gameID);
        String team = teamGetter(game,username);
        var gameMessage = new GameMessage(game);
        var notifMessage = new NotificationMessage((String.format("Player: %s has joined the game as %s",username,team)));

        connections.broadcast(gameID,session,notifMessage);
        ctx.send(new Gson().toJson(gameMessage));
    }

    private void leave(String authToken, int gameID, Session session)
            throws BadRequestException, DataAccessException, IOException, UnauthorizedException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);

        var message = new NotificationMessage((String.format("Player: %s has left the game",userService.getUser(authToken))));

        connections.broadcast(gameID,session,message);
        connections.remove(session);
    }

    private static String teamGetter(GameData game, String username)
    {
        String team;
        if(Objects.equals(game.whiteUsername(), username))
        {
            team ="white";
        }
        else if (Objects.equals(game.blackUsername(), username))
        {
            team ="black";
        }
        else
        {
            team = "observer";
        }
        return team;
    }
}
