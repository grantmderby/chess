package websocket.messages;

import chess.ChessGame;
import model.GameData;

public class GameMessage extends ServerMessage
{
    private final GameData game;
    public GameMessage(GameData game)
    {

        super(ServerMessageType.LOAD_GAME);
        this.game = game;
    }

    public GameData getGame()
    {
        return game;
    }
}
