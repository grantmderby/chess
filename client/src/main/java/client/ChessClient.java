package client;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import client.websocket.ServerMessageObserver;
import client.websocket.WebSocketFacade;
import exception.ResponseException;
import model.GameData;
import response.GameInfo;
import websocket.messages.*;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Scanner;

import static ui.EscapeSequences.*;

public class ChessClient implements ServerMessageObserver
{
    private final ServerFacade server;
    private State state = State.SIGNEDOUT;
    private String token;
    private String currentUser;
    private List<GameInfo> lastListedGames;
    private final BoardMaker renderer;
    private GameData game;
    String playerColor;
    private final WebSocketFacade ws;

    public ChessClient(String serverURL)
    {
        server = new ServerFacade(serverURL);
        ws = new WebSocketFacade(serverURL, this);
        renderer = new BoardMaker();
    }
    public void run()
    {
        System.out.println(SET_TEXT_COLOR_GREEN + WHITE_KING + "Welcome to Chess. Sign in or create an account to start.");
        System.out.print(help());


        Scanner scanner = new Scanner(System.in);
        var result = "";
        while (!result.equals("quit"))
        {
            printPrompt();
            String line = scanner.nextLine();

            try
            {
                result = eval(line);
                System.out.print(SET_TEXT_COLOR_BLUE + result + SET_TEXT_COLOR_GREEN);
            } catch (Throwable e)
            {
                var msg = e.toString();
                System.out.print(msg);
            }
        }
        System.out.println();
    }
    public String eval(String input)
    {
        try
        {
            String[] tokens = input.toLowerCase().split(" ");
            String cmd = (tokens.length > 0) ? tokens[0] : "help";
            String[] params = Arrays.copyOfRange(tokens, 1, tokens.length);
            if (state == State.SIGNEDOUT)
            {
                return switch (cmd)
                {
                    case "register" -> registerUser(params);
                    case "login" -> loginUser(params);
                    case "quit" -> "quit";
                    default -> help();
                };
            } else if (state == State.SIGNEDIN)
            {
                return switch (cmd)
                {
                    case "creategame" -> createGame(params);
                    case "joingame" -> joinGame(params);
                    case "observegame" -> observeGame(params);
                    case "listgames" -> listGames();
                    case "logout" -> logoutUser();
                    case "quit" -> "quit";
                    default -> help();
                };
            } else if (state == State.PLAYING)
            {
                return switch (cmd)
                {
                    case "redraw" -> redraw();
                    case "highlight" -> highlight(params);
                    case "makemove" -> makeMove(params);
                    case "resign" -> resign();
                    case "leave" -> leave();
                    case "quit" -> quit();
                    default -> help();
                };
            } else if (state == State.OBSERVER)
            {
                return switch (cmd)
                {
                    case "redraw" -> redraw();
                    case "leave" -> leave();
                    case "quit" -> quit();
                    default -> help();
                };
            } else
            {
                throw new ResponseException(400, "Error: Invalid state");
            }
        } catch (ResponseException ex)
        {
            return ex.getMessage();
        }
    }
    public void notify(ServerMessage message)
    {
        switch (message.getServerMessageType())
        {
            case ERROR ->
            {
                ErrorMessage errorMessage = (ErrorMessage) message;
                System.out.println(SET_TEXT_COLOR_RED + "Error: " + errorMessage.getErrorMessage() + "\n" + SET_TEXT_COLOR_GREEN);
            }
            case LOAD_GAME ->
            {
                GameMessage gameMessage = (GameMessage) message;
                game = gameMessage.getGame();
                if (Objects.equals(currentUser, game.blackUsername()))
                {
                    playerColor = "BLACK";
                } else
                {
                    playerColor = "WHITE";
                }
                System.out.println("\n" + renderer.boardRenderer(playerColor,
                        game.game().getBoard(), false, null) + SET_TEXT_COLOR_GREEN + "\n" + help());
            }
            case NOTIFICATION ->
            {
                NotificationMessage notifMessage = (NotificationMessage) message;
                System.out.println(SET_TEXT_COLOR_YELLOW + notifMessage.getNotifMessage() + SET_TEXT_COLOR_GREEN + "\n");
            }
        }
        printPrompt();
    }

    private void printPrompt()
    {
        System.out.print(SET_TEXT_COLOR_GREEN + "\n" + ">>> ");
    }
    private String help()
    {
        if (state == State.SIGNEDIN)
        {
            return """
                    - help
                    - listGames (List the games available to play or observe)
                    - createGame <gameName> (What would you like to name the new game?)
                    - joinGame <gameNumber> <playerColor> (WHITE|BLACK)
                    - observeGame <gameNumber> (See the current board state of a specific game)
                    - logout
                    - quit (closes the application)
                    """;
        } else if (state == State.PLAYING)
        {
            return """
                    - help
                    - redraw (redraws the board)
                    - highlight <position> (ie: entering e2 highlights all valid moves of the piece at e2.)
                    - makeMove <position 1> <position 2> (ie: entering e2 e4 moves the piece at e2 to e4, if valid.)
                    - resign (forfeit the game)
                    - leave (leave the game, you can come back later)
                    - quit (closes the application)
                    """;
        } else if (state == State.OBSERVER)
        {
            return """
                    - help
                    - redraw (redraws the board)
                    - leave (leave the game, you can come back later)
                    - quit (closes the application)
                    """;
        } else
        {
            return """
                    - help
                    - register <username> <password> <email> (Create a chess account)
                    - login <username> <password>
                    - quit (closes the application)
                    """;
        }
    }
    private String highlight(String... params) throws ResponseException
    {
        assertPlaying();
        if (params.length >= 1)
        {
            String position = params[0];

            if (position.length() != 2)
            {
                throw new ResponseException(400,
                        "Error: requires <col a-h & row 1-8, ie: e2>\n" + help());
            }
            int posRow, posCol;
            posRow = Character.getNumericValue(position.charAt(1));
            posCol = position.charAt(0) + 1 - 'a';


            if (posRow < 1 || posCol < 1 || posRow > 8 || posCol > 8)
            {
                throw new ResponseException(400,
                        "Error: requires <col a-h & row 1-8, ie: e2>\n" + help());
            }
            var positionToHighlight = new ChessPosition(posRow, posCol);
            if (game.game().getBoard().getPiece(positionToHighlight) == null)
            {
                throw new ResponseException(400,
                        "Error: cannot highlight an empty square\n" + help());
            }
            return renderer.boardRenderer(playerColor,
                    game.game().getBoard(),
                    true,
                    new ChessPosition(posRow, posCol)) + help();
        }
        throw new ResponseException(400,
                "Error: requires <col a-h & row 1-8, ie: e2>\n" + help());
    }
    private String redraw() throws ResponseException
    {
        assertInGame();
        return String.format(renderer.boardRenderer(playerColor,
                game.game().getBoard(), false, null) + SET_TEXT_COLOR_GREEN + "\n" + help());
    }
    private String resign() throws ResponseException
    {
        assertPlaying();
        System.out.println("Are you sure you wish to resign? <Y/N>");
        Scanner scanner = new Scanner(System.in);
        String line = scanner.nextLine();
        if (Objects.equals(line.toLowerCase(), "y"))
        {
            ws.resign(token, game.gameId());
        }
        return help();
    }
    private String leave() throws ResponseException
    {
        assertInGame();
        ws.leave(token, game.gameId());
        state = State.SIGNEDIN;
        return help();
    }
    private String quit() throws ResponseException
    {
        leave();
        return "quit";
    }
    private String makeMove(String... params) throws ResponseException
    {
        assertPlaying();
        if (params.length >= 2)
        {
            String startingPosition = params[0];
            String endingPosition = params[1];
            String promotionPiece = "";
            if (params.length > 2)
            {
                promotionPiece = params[2];
            }

            if (startingPosition.length() != 2 || endingPosition.length() != 2)
            {
                throw new ResponseException(400,
                        "Error: requires <col a-h & row 1-8, ie: e2> <col a-h & row 1-8, ie: e4>\n" + help());
            } else if (startingPosition.equals(endingPosition))
            {
                throw new ResponseException(400, "Error: starting and ending positions cannot be the same\n" + help());
            }
            int startingPosRow, startingPosCol, endingPosRow, endingPosCol;
            startingPosRow = Character.getNumericValue(startingPosition.charAt(1));
            startingPosCol = startingPosition.charAt(0) + 1 - 'a';
            endingPosRow = Character.getNumericValue(endingPosition.charAt(1));
            endingPosCol = endingPosition.charAt(0) + 1 - 'a';

            if (startingPosRow < 1 || startingPosCol < 1 || endingPosRow < 1 || endingPosCol < 1)
            {
                throw new ResponseException(400,
                        "Error: requires <col a-h & row 1-8, ie: e2> <col a-h & row 1-8, ie: e4>\n" + help());
            }

            if (startingPosRow > 8 || startingPosCol > 8 || endingPosRow > 8 || endingPosCol > 8)
            {
                throw new ResponseException(400,
                        "Error: requires <col a-h & row 1-8, ie: e2> <col a-h & row 1-8, ie: e4>\n" + help());
            }

            var desiredEndingPosition = new ChessPosition(endingPosRow, endingPosCol);
            var desiredStartingPosition = new ChessPosition(startingPosRow, startingPosCol);
            var move = getChessMove(promotionPiece, desiredStartingPosition, desiredEndingPosition);

            ws.makeMove(token, game.gameId(), move);
            return help();
        }
        throw new ResponseException(400,
                "Error: requires <col a-h & row 1-8, ie: e2> <col a-h & row 1-8, ie: e4>\n" + help());
    }
    private ChessMove getChessMove(String promotionPiece,
                                   ChessPosition desiredStartingPosition,
                                   ChessPosition desiredEndingPosition) throws ResponseException
    {
        ChessPiece.PieceType requestedPromotionPiece = null;
        if (!Objects.equals(promotionPiece, ""))
        {
            switch (promotionPiece.toLowerCase())
            {
                case "bishop" -> requestedPromotionPiece = ChessPiece.PieceType.BISHOP;
                case "knight" -> requestedPromotionPiece = ChessPiece.PieceType.KNIGHT;
                case "queen" -> requestedPromotionPiece = ChessPiece.PieceType.QUEEN;
                case "rook" -> requestedPromotionPiece = ChessPiece.PieceType.ROOK;
                default -> throw new ResponseException(400,
                        "Error: Invalid promotion piece. bishop/knight/queen/rook only\n" + help());
            }
        }

        return new ChessMove(desiredStartingPosition, desiredEndingPosition, requestedPromotionPiece);
    }
    private String registerUser(String... params) throws ResponseException
    {
        assertSignedOut();
        if (params.length >= 3)
        {
            String username = params[0];
            String password = params[1];
            String email = params[2];
            var response = server.registerUser(username, password, email);
            state = State.SIGNEDIN;
            token = response.authToken();
            currentUser = response.username();
            return String.format(ERASE_SCREEN + "%s logged in\n" + help(), currentUser);
        }
        throw new ResponseException(400, "Error: requires <username> <password> <email>\n" + help());
    }
    private String loginUser(String... params) throws ResponseException
    {
        assertSignedOut();
        if (params.length >= 2)
        {
            String username = params[0];
            String password = params[1];
            var response = server.loginUser(username, password);
            state = State.SIGNEDIN;
            token = response.authToken();
            currentUser = response.username();
            return String.format(ERASE_SCREEN + "%s logged in\n" + help(), currentUser);
        }
        throw new ResponseException(400, "Error: requires <username> <password>\n" + help());
    }
    private String logoutUser() throws ResponseException
    {
        assertSignedIn();
        server.logoutUser(token);
        state = State.SIGNEDOUT;
        return String.format(ERASE_SCREEN + "%s logged out\n" + help(), currentUser);
    }
    private String createGame(String... params) throws ResponseException
    {
        assertSignedIn();
        if (params.length >= 1)
        {
            String gameName = params[0];
            var response = server.createGame(token, gameName);
            return String.format(ERASE_SCREEN + "Game: %s with ID: %d was created successfully\n" + help(),
                    gameName,
                    response);
        }
        throw new ResponseException(400, "Error: requires <gameName>\n" + help());
    }
    private String listGames() throws ResponseException
    {
        assertSignedIn();
        var response = server.listGames(token);
        int i = 0;
        StringBuilder responseString = new StringBuilder();
        lastListedGames = response.games();
        if (lastListedGames.isEmpty())
        {
            responseString.append("There are no games created yet.\n");
        }
        for (var gameInfo : lastListedGames)
        {

            i++;
            responseString.append(String.format("Game " + i + ": %s\n", gameInfo.gameName()));
            if (gameInfo.whiteUsername() == null)
            {
                responseString.append("White Team: \n");
            } else
            {
                responseString.append(String.format("White Team: %s\n", gameInfo.whiteUsername()));
            }
            if (gameInfo.blackUsername() == null)
            {
                responseString.append("Black Team: \n\n");
            } else
            {
                responseString.append(String.format("Black Team: %s\n\n", gameInfo.blackUsername()));
            }
        }

        return String.format("%s\n" + help(), responseString);
    }
    private String joinGame(String... params) throws ResponseException
    {
        listGames();
        if (params.length >= 2)
        {
            try
            {
                int gameNumber = Integer.parseInt(params[0]);
                if (gameNumber <= lastListedGames.size() && gameNumber > 0)
                {
                    String playerColor = params[1].toUpperCase();
                    var gameInfo = lastListedGames.get(gameNumber - 1);
                    server.joinGame(token, playerColor, gameInfo.gameID());
                    listGames();
                    ws.connect(token, gameInfo.gameID());
                    state = State.PLAYING;
                    return String.format("%s has joined game %s as color %s\n",
                            currentUser,
                            gameInfo.gameName(),
                            playerColor);
                }
                throw new ResponseException(400, "Error: the game number you chose does not exist\n" + help());
            } catch (NumberFormatException e)
            {
                throw new ResponseException(400, "Error: the game number you chose does not exist\n" + help());
            }
        }
        throw new ResponseException(400, "Error: requires <gameNumber> <playerColor> (WHITE|BLACK)\n" + help());
    }
    private String observeGame(String... params) throws ResponseException
    {
        listGames();
        if (params.length >= 1)
        {
            try
            {
                int gameNumber = Integer.parseInt(params[0]);
                if (gameNumber <= lastListedGames.size() && gameNumber > 0)
                {
                    var gameInfo = lastListedGames.get(gameNumber - 1);
                    ws.connect(token, gameInfo.gameID());
                    state = State.OBSERVER;
                    return String.format("%s is observing game %s\n", currentUser, gameInfo.gameName());
                }
                throw new ResponseException(400, "Error: the game number you chose does not exist\n" + help());
            } catch (NumberFormatException e)
            {
                throw new ResponseException(400, "Error: the game number you chose does not exist\n" + help());
            }
        }
        throw new ResponseException(400, "Error: requires <gameNumber>\n" + help());
    }
    private void assertSignedIn() throws ResponseException
    {
        if (state == State.SIGNEDOUT)
        {
            throw new ResponseException(400, "You must log in\n" + help());
        }
    }
    private void assertSignedOut() throws ResponseException
    {
        if (state != State.SIGNEDOUT)
        {
            throw new ResponseException(400, "You must log out fist in order to register or log in\n" + help());
        }
    }
    private void assertPlaying() throws ResponseException
    {
        if (state != State.PLAYING)
        {
            throw new ResponseException(400, "You must join a game before trying to perform game actions\n" + help());
        }
    }
    private void assertInGame() throws ResponseException
    {
        if (state != State.PLAYING && state != State.OBSERVER)
        {
            throw new ResponseException(400,
                    "You can only perform this action if you are playing or observing a game\n" + help());
        }
    }
}