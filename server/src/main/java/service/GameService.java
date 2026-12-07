package service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import chess.ChessMove;
import chess.InvalidMoveException;
import dataaccess.*;
import model.*;
import response.*;
import exception.*;


public class GameService
{

    GameDao gameDao;
    AuthDao authDao;

    public GameService(AuthDao authDao, GameDao gameDao)
    {

        this.gameDao = gameDao;
        this.authDao = authDao;
    }

    public List<GameInfo> listGames(String authToken) throws UnauthorizedException, DataAccessException
    {
        verifyAuth(authToken);

        List<GameInfo> gameInfo = new ArrayList<>();
        var gameList = gameDao.listGames();

        for (GameData g : gameList)
        {
            gameInfo.add(new GameInfo(g.gameId(), g.whiteUsername(), g.blackUsername(), g.gameName()));
        }

        return gameInfo;
    }

    public int createGame(String authToken, String gameName) throws UnauthorizedException, DataAccessException, BadRequestException
    {

        if (gameName == null)
        {
            throw new BadRequestException("Game name was not included in request");
        }

        verifyAuth(authToken);

        return gameDao.createGame(gameName);
    }

    public void joinGame(String authToken, String playerColor, int gameID)
            throws DataAccessException, UnauthorizedException, BadRequestException, AlreadyTakenException
    {
        verifyGameID(gameID);
        verifyAuth(authToken);

        var game = gameDao.getGame(gameID);

        if (Objects.equals(playerColor, "WHITE"))
        {
            if (game.whiteUsername() == null || Objects.equals(game.whiteUsername(),authDao.getAuth(authToken).username()))
            {
                var newGame = new GameData(game.gameId(),
                        authDao.getAuth(authToken).username(),
                        game.blackUsername(),
                        game.gameName(),
                        game.game());
                gameDao.updateGame(newGame);
            } else
            {
                throw new AlreadyTakenException("This player slot is already taken");
            }
        } else if (Objects.equals(playerColor, "BLACK"))
        {
            if (game.blackUsername() == null || Objects.equals(game.blackUsername(),authDao.getAuth(authToken).username()))
            {
                var newGame = new GameData(game.gameId(),
                        game.whiteUsername(),
                        authDao.getAuth(authToken).username(),
                        game.gameName(),
                        game.game());

                gameDao.updateGame(newGame);
            } else
            {
                throw new AlreadyTakenException("This player slot is already taken");
            }
        } else
        {
            throw new BadRequestException("Did not provide a valid player color");
        }

    }

    public void leaveGame(String authToken, int gameID) throws BadRequestException, DataAccessException, UnauthorizedException
    {
        verifyGameID(gameID);
        verifyAuth(authToken);
        var username = authDao.getAuth(authToken).username();
        var game = gameDao.getGame(gameID);

        if(Objects.equals(username, game.whiteUsername()))
        {
            var newGame = new GameData(game.gameId(),
                    null,
                    game.blackUsername(),
                    game.gameName(),
                    game.game());
            gameDao.updateGame(newGame);
        }
        if(Objects.equals(username, game.blackUsername()))
        {
            var newGame = new GameData(game.gameId(),
                    game.whiteUsername(),
                    null,
                    game.gameName(),
                    game.game());
            gameDao.updateGame(newGame);
        }
    }

    public void makeMove(String authToken, int gameID, ChessMove move)
            throws UnauthorizedException,
            BadRequestException,
            DataAccessException,
            InvalidMoveException
    {
        var game = getGame(authToken,gameID);
        game.game().makeMove(move);
        var updatedGame = new GameData(game.gameId(),game.whiteUsername(),game.blackUsername(),game.gameName(),game.game());
        gameDao.updateGame(updatedGame);
    }

    public void setGameOver(String authToken, int gameID) throws UnauthorizedException, BadRequestException, DataAccessException
    {
        var game = getGame(authToken,gameID);
        game.game().setGameOver();
        var updatedGame = new GameData(game.gameId(),game.whiteUsername(),game.blackUsername(),game.gameName(),game.game());
        gameDao.updateGame(updatedGame);
    }

    public void verifyAuth(String authToken) throws DataAccessException, UnauthorizedException
    {
        if (authDao.getAuth(authToken)==null)
        {
            throw new UnauthorizedException("Unauthorized to perform this action");
        }
    }

    public void verifyGameID(int gameID) throws DataAccessException, BadRequestException
    {

        if(gameID==0 || gameDao.getGame(gameID)==null)
        {
            throw new BadRequestException("Specified GameID does not exist");
        }
    }

    public GameData getGame(String authToken, int gameID) throws UnauthorizedException, DataAccessException, BadRequestException
    {
        verifyAuth(authToken);
        verifyGameID(gameID);
        return gameDao.getGame(gameID);
    }

    public void clearGameData() throws DataAccessException
    {
        gameDao.clearGames();
    }
}
