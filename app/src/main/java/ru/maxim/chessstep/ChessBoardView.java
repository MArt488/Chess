package ru.maxim.chessstep;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;

import java.util.List;
import java.util.Locale;

public final class ChessBoardView extends View {
    public interface TapListener { void tapped(String square); }
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Board board;
    private boolean whiteBottom = true;
    private String selected = null;
    private Move lastMove = null;
    private List<Move> legal;
    private TapListener tapListener;

    private static final int LIGHT = Color.rgb(234, 225, 205);
    private static final int DARK = Color.rgb(110, 145, 163);
    private static final int HIGHLIGHT = Color.rgb(251, 210, 96);
    private static final int GREEN = Color.rgb(53, 117, 78);

    public ChessBoardView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null); // Piece outline draws consistently.
    }

    public void setPosition(Board board, boolean whiteBottom, String selected,
                            List<Move> legal, Move lastMove) {
        this.board = board;
        this.whiteBottom = whiteBottom;
        this.selected = selected;
        this.legal = legal;
        this.lastMove = lastMove;
        invalidate();
    }

    public void onTap(TapListener listener) { tapListener = listener; }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, width);
    }

    private String squareAt(int col, int row) {
        int file = whiteBottom ? col : 7 - col;
        int rank = whiteBottom ? 7 - row : row;
        return String.valueOf((char)('a' + file)) + (rank + 1);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (board == null) return;
        float side = getWidth() / 8f;
        RectF tile = new RectF();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            String sqName = squareAt(c, r);
            int file = sqName.charAt(0) - 'a';
            int rank = sqName.charAt(1) - '1';
            boolean dark = ((file + rank) & 1) == 0;
            float x = c * side, y = r * side;
            tile.set(x, y, x + side, y + side);
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark ? DARK : LIGHT);
            canvas.drawRect(tile, p);

            if (lastMove != null && (equalsSquare(lastMove.getFrom(), sqName) ||
                                     equalsSquare(lastMove.getTo(), sqName))) {
                p.setColor(Color.argb(95, 253, 207, 70));
                canvas.drawRect(tile, p);
            }
            if (sqName.equals(selected)) {
                p.setColor(Color.argb(135, 251, 210, 96));
                canvas.drawRect(tile, p);
            }

            boolean destination = false;
            if (selected != null && legal != null) for (Move move : legal) {
                if (equalsSquare(move.getFrom(), selected) && equalsSquare(move.getTo(), sqName)) {
                    destination = true;
                    break;
                }
            }
            Square sq = Square.fromValue(sqName.toUpperCase(Locale.ROOT));
            Piece piece = board.getPiece(sq);
            if (destination) {
                p.setColor(Color.argb(145, 43, 111, 73));
                p.setStyle(piece == Piece.NONE ? Paint.Style.FILL : Paint.Style.STROKE);
                p.setStrokeWidth(side * .075f);
                canvas.drawCircle(x + side / 2, y + side / 2,
                        side * (piece == Piece.NONE ? .13f : .43f), p);
                p.setStyle(Paint.Style.FILL);
            }
            String symbol = chessGlyph(piece);
            if (!symbol.isEmpty()) {
                float font = side * .81f;
                p.setTextSize(font);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                Paint.FontMetrics fm = p.getFontMetrics();
                float baseline = y + side * .5f - (fm.ascent + fm.descent) * .5f;
                boolean white = piece.name().startsWith("WHITE_");
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(side * .028f);
                p.setColor(white ? Color.rgb(34, 40, 47) : Color.rgb(240, 241, 236));
                canvas.drawText(symbol, x + side / 2, baseline, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(white ? Color.rgb(252, 251, 246) : Color.rgb(28, 35, 45));
                canvas.drawText(symbol, x + side / 2, baseline, p);
            }
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(side * .17f);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark ? Color.rgb(233, 236, 233) : Color.rgb(66, 93, 106));
            if (c == 0) canvas.drawText(sqName.substring(1), x + side * .07f, y + side * .19f, p);
            if (r == 7) canvas.drawText(sqName.substring(0, 1),
                    x + side * .80f, y + side * .93f, p);
        }
    }

    private static boolean equalsSquare(Square square, String value) {
        return square.toString().equalsIgnoreCase(value);
    }

    private static String chessGlyph(Piece piece) {
        switch (piece) {
            case WHITE_KING: return "♔";
            case WHITE_QUEEN: return "♕";
            case WHITE_ROOK: return "♖";
            case WHITE_BISHOP: return "♗";
            case WHITE_KNIGHT: return "♘";
            case WHITE_PAWN: return "♙";
            case BLACK_KING: return "♚";
            case BLACK_QUEEN: return "♛";
            case BLACK_ROOK: return "♜";
            case BLACK_BISHOP: return "♝";
            case BLACK_KNIGHT: return "♞";
            case BLACK_PAWN: return "♟";
            default: return "";
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            performClick();
            int col = (int)(event.getX() / (getWidth() / 8f));
            int row = (int)(event.getY() / (getWidth() / 8f));
            if (col >= 0 && col < 8 && row >= 0 && row < 8 && tapListener != null)
                tapListener.tapped(squareAt(col, row));
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
