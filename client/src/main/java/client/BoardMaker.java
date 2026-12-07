package client;

import chess.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;

import static ui.EscapeSequences.*;


public class BoardMaker
{

    public String boardRenderer(String playerColor, ChessBoard board,boolean highlight,ChessPosition position)
    {

        StringBuilder result = new StringBuilder();
        result.append(SET_TEXT_COLOR_BLUE + EMPTY);
        columnLetterPrint(playerColor, result);
        Collection<ChessMove> moves = new ArrayList<>();

        if(highlight)
        {
            ChessGame game = new ChessGame(board);
            moves = game.validMoves(position);
        }

        result.append("\n");

        if (Objects.equals(playerColor, "WHITE"))
        {
            for (int i = 7; i >= 0; i--)
            {
                result.append(i + 1).append(" ");

                for (int k = 0; k < 8; k++)
                {
                    backgroundHelper(board, highlight, result, moves, i, k);
                }
                result.append(" ").append(i + 1).append("\n");
            }
        }

        if (Objects.equals(playerColor, "BLACK"))
        {
            for (int i = 0; i < 8; i++)
            {
                result.append(8 - i).append(" ");

                for (int k = 7; k >= 0; k--)
                {
                    backgroundHelper(board, highlight, result, moves, i, k);
                }
                result.append(8 - i).append(" ").append("\n");
            }
        }
        result.append(EMPTY);
        columnLetterPrint(playerColor, result);

        return "" + result;
    }

    private void backgroundHelper(ChessBoard board, boolean highlight, StringBuilder result, Collection<ChessMove> moves, int i, int k)
    {
        if(highlight)
        {
            var startingPosition = new ChessPosition(i+1,k+1);
            for(var move : moves)
            {
                if(Objects.equals(move.getStartPosition(),startingPosition))
                {
                    result.append(SET_BG_COLOR_GREEN);
                }
                else if(Objects.equals(move.getEndPosition(),startingPosition))
                {
                    result.append(SET_BG_COLOR_MAGENTA);
                }
                else if ((i + k) % 2 == 1)
                {
                    result.append(SET_BG_COLOR_WHITE);
                } else
                {
                    result.append(SET_BG_COLOR_DARK_GREY);
                }
            }
        }
        else if ((i + k) % 2 == 1)
        {
            result.append(SET_BG_COLOR_WHITE);
        } else
        {
            result.append(SET_BG_COLOR_DARK_GREY);
        }
        symbolFor(i, k, board, result);

        result.append(RESET_BG_COLOR);
    }

    private void columnLetterPrint(String playerColor, StringBuilder result)
    {
        if (Objects.equals(playerColor, "WHITE"))
        {
            for (char c = 'a'; c <= 'h'; c++)
            {
                result.append(c).append("\u2003 ");
            }
        } else
        {
            for (char c = 'h'; c >= 'a'; c--)
            {
                result.append(c).append("\u2003 ");
            }
        }
    }

    private void symbolFor(int i, int k, ChessBoard board, StringBuilder result)
    {
        var piece = board.getPiece(new ChessPosition(i + 1, k + 1));
        if (piece != null)
        {
            if (piece.getTeamColor() == ChessGame.TeamColor.BLACK)
            {
                pieceSelector(result,
                        piece,
                        BLACK_KING,
                        BLACK_QUEEN,
                        BLACK_KNIGHT,
                        BLACK_ROOK,
                        BLACK_BISHOP,
                        BLACK_PAWN);
            } else
            {
                pieceSelector(result,
                        piece,
                        WHITE_KING,
                        WHITE_QUEEN,
                        WHITE_KNIGHT,
                        WHITE_ROOK,
                        WHITE_BISHOP,
                        WHITE_PAWN);
            }
        } else
        {
            result.append(EMPTY);
        }
    }

    private void pieceSelector(StringBuilder result,
                               ChessPiece piece,
                               String king,
                               String queen,
                               String knight,
                               String rook,
                               String bishop,
                               String pawn)
    {
        switch (piece.getPieceType())
        {
            case ChessPiece.PieceType.KING -> result.append(king);
            case ChessPiece.PieceType.QUEEN -> result.append(queen);
            case ChessPiece.PieceType.KNIGHT -> result.append(knight);
            case ChessPiece.PieceType.ROOK -> result.append(rook);
            case ChessPiece.PieceType.BISHOP -> result.append(bishop);
            case ChessPiece.PieceType.PAWN -> result.append(pawn);
        }
    }
}
