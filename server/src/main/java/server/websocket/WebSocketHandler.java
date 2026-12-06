package server.websocket;

import chess.*;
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
import websocket.commands.*;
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
        try
        {
            UserGameCommand action = new Gson().fromJson(ctx.message(), UserGameCommand.class);

            var authToken = action.getAuthToken();
            var gameID = action.getGameID();
            var session = ctx.session;

            switch(action.getCommandType())
            {
                case CONNECT -> connect(authToken,gameID,session,ctx);
                case MAKE_MOVE ->
                {
                    MakeMoveCommand moveCommand = new Gson().fromJson(ctx.message(),MakeMoveCommand.class);
                    makeMove(authToken,gameID,moveCommand.getMove(),session, ctx);
                }
                case LEAVE -> leave(authToken,gameID,session);
                case RESIGN -> resign(authToken,gameID,session,ctx);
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
            //e.printStackTrace();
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

    private void connect(String authToken, int gameID, Session session, WsMessageContext ctx)
            throws UnauthorizedException, DataAccessException, BadRequestException, IOException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        connections.add(gameID,session);

        var username = userService.getUser(authToken);
        var game = gameService.getGame(authToken, gameID);
        String team = teamGetter(game,username);
        var gameMessage = new GameMessage(game);
        var notifMessage = new NotificationMessage((String.format("%s has joined the game as %s",username,team)));

        connections.broadcast(gameID,session,notifMessage);
        ctx.send(new Gson().toJson(gameMessage));
    }

    private void makeMove(String authToken, int gameID, ChessMove move, Session session, WsMessageContext ctx)
            throws UnauthorizedException, DataAccessException, BadRequestException, IOException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        var username = userService.getUser(authToken);
        var game = gameService.getGame(authToken,gameID);
        var team = teamGetter(game,username);

        if(game.game().getGameOver())
        {
            var errorMessage = new ErrorMessage("Error: This game has ended");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        if(team.equals("white") && game.game().getTeamTurn()!= ChessGame.TeamColor.WHITE)
        {
            var errorMessage = new ErrorMessage("Error: You cannot move an opponent's piece");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        if(team.equals("black") && game.game().getTeamTurn()!= ChessGame.TeamColor.BLACK)
        {
            var errorMessage = new ErrorMessage("Error: You cannot move an opponent's piece");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        if(team.equals("observer"))
        {
            var errorMessage = new ErrorMessage("Error: Observers cannot make moves");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        try
        {
            gameService.makeMove(authToken,gameID,move);
        }
        catch (InvalidMoveException e)
        {
            var errorMessage = new ErrorMessage(e.getMessage());
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        game = gameService.getGame(authToken,gameID);

        var notifMessage = new NotificationMessage((String.format("%s has made the move %s",username,move)));
        connections.broadcast(gameID,session,notifMessage);

        if(team.equals("white"))
        {
            if(game.game().isInCheckmate(ChessGame.TeamColor.BLACK))
            {
                gameService.setGameOver(authToken,gameID);
                var statusMessage = new NotificationMessage(String.format("%s is in checkmate!",game.blackUsername()));
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }

            else if(game.game().isInCheck(ChessGame.TeamColor.BLACK))
            {
                var statusMessage = new NotificationMessage(String.format("%s is in check!",game.blackUsername()));
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }

            else if(game.game().isInStalemate(ChessGame.TeamColor.BLACK))
            {
                gameService.setGameOver(authToken,gameID);
                var statusMessage = new NotificationMessage("The game is a stalemate!");
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }
        }

        if(team.equals("black"))
        {
            if(game.game().isInCheckmate(ChessGame.TeamColor.WHITE))
            {
                gameService.setGameOver(authToken,gameID);
                var statusMessage = new NotificationMessage(String.format("%s is in checkmate!",game.whiteUsername()));
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }

            else if(game.game().isInCheck(ChessGame.TeamColor.WHITE))
            {
                var statusMessage = new NotificationMessage(String.format("%s is in check!",game.whiteUsername()));
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }

            else if(game.game().isInStalemate(ChessGame.TeamColor.WHITE))
            {
                gameService.setGameOver(authToken,gameID);
                var statusMessage = new NotificationMessage("The game is a stalemate!");
                connections.broadcast(gameID,session,statusMessage);
                ctx.send(new Gson().toJson(statusMessage));
            }
        }
        game = gameService.getGame(authToken,gameID);
        var gameMessage = new GameMessage(game);
        connections.broadcast(gameID,session,gameMessage);
        ctx.send(new Gson().toJson(gameMessage));
    }

    private void leave(String authToken, int gameID, Session session)
            throws BadRequestException, DataAccessException, IOException, UnauthorizedException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);

        var message = new NotificationMessage((String.format("%s has left the game",userService.getUser(authToken))));
        
        gameService.leaveGame(authToken,gameID);

        connections.broadcast(gameID,session,message);
        connections.remove(session);
    }
    
    private void resign(String authToken, int gameID, Session session, WsMessageContext ctx)
            throws UnauthorizedException, DataAccessException, BadRequestException, IOException
    {
        gameService.verifyAuth(authToken);
        gameService.verifyGameID(gameID);
        var username = userService.getUser(authToken);
        var game = gameService.getGame(authToken,gameID);
        var team = teamGetter(game,username);

        if(game.game().getGameOver())
        {
            var errorMessage = new ErrorMessage("Error: This game has ended");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        /*if(team.equals("white") && game.game().getTeamTurn()!= ChessGame.TeamColor.WHITE)
        {
            var errorMessage = new ErrorMessage("Error: You can only resign during your turn");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        if(team.equals("black") && game.game().getTeamTurn()!= ChessGame.TeamColor.BLACK)
        {
            var errorMessage = new ErrorMessage("Error: You can only resign during your turn");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }*/

        if(team.equals("observer"))
        {
            var errorMessage = new ErrorMessage("Error: Observers cannot resign");
            ctx.send(new Gson().toJson(errorMessage));
            return;
        }

        gameService.setGameOver(authToken,gameID);
        var statusMessage = new NotificationMessage(String.format("%s has resigned!",username));
        connections.broadcast(gameID,session,statusMessage);
        var notifMessage = new NotificationMessage("You have resigned!");
        ctx.send(new Gson().toJson(notifMessage));
    }

    private static String teamGetter(GameData game, String username)
    {
        String team;
        if(Objects.equals(game.whiteUsername(), username))
        {
            team = "white";
        }
        else if (Objects.equals(game.blackUsername(), username))
        {
            team = "black";
        }
        else
        {
            team = "observer";
        }
        return team;
    }
}
