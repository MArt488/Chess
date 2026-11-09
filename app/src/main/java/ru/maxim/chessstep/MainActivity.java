package ru.maxim.chessstep;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Insets;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** ChessStep: manual-trigger Stockfish play with legal human overrides. */
public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(14, 19, 32);
    private static final int CARD = Color.rgb(27, 35, 54);
    private static final int TEXT = Color.rgb(244, 246, 249);
    private static final int MUTED = Color.rgb(176, 191, 211);
    private static final int ACCENT = Color.rgb(101, 190, 153);

    private Board board;
    private ChessBoardView boardView;
    private StockfishEngine engine;
    private final List<String> moves = new ArrayList<>();
    private String selected;
    private boolean flipped = false;
    private boolean thinking = false;
    private boolean manualMode = true;
    private Side engineSide = Side.BLACK;
    private int skillLevel = 16;
    private boolean eloMode = false;
    private int targetElo = 2000;
    private int thinkMs = 1200;
    private int threads = 2;
    private int hashMb = 32;
    private long requestSerial = 0;
    private TextView status, subtitle, history;
    private Button engineButton, flipButton, undoButton, settingsButton;
    private SharedPreferences preferences;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        preferences = getSharedPreferences("chessstep", MODE_PRIVATE);
        restorePreferences();
        engine = new StockfishEngine(this);
        board = new Board();
        restoreMoves();
        buildInterface();
        updateUi();
        // In manual mode no UCI work is performed on start or after a user's move.
        // Automatic mode resumes only when the user explicitly activates that mode.
    }

    private void restorePreferences() {
        manualMode = preferences.getBoolean("manual", true);
        engineSide = preferences.getBoolean("black", true) ? Side.BLACK : Side.WHITE;
        skillLevel = preferences.getInt("skill", 16);
        eloMode = preferences.getBoolean("eloMode", false);
        targetElo = preferences.getInt("elo", 2000);
        thinkMs = preferences.getInt("thinkMs", 1200);
        threads = preferences.getInt("threads", 2);
        hashMb = preferences.getInt("hash", 32);
        flipped = preferences.getBoolean("flipped", false);
    }

    private void restoreMoves() {
        String saved = preferences.getString("moves", "");
        for (String uci : saved.split("\\s+")) {
            if (uci.isEmpty()) continue;
            Move move = findLegal(uci);
            if (move == null) { board = new Board(); moves.clear(); break; }
            board.doMove(move);
            moves.add(uci);
        }
    }

    private void save() {
        preferences.edit()
                .putString("moves", String.join(" ", moves))
                .putBoolean("manual", manualMode)
                .putBoolean("black", engineSide == Side.BLACK)
                .putBoolean("eloMode", eloMode)
                .putInt("skill", skillLevel)
                .putInt("elo", targetElo)
                .putInt("thinkMs", thinkMs)
                .putInt("threads", threads)
                .putInt("hash", hashMb)
                .putBoolean("flipped", flipped)
                .apply();
    }

    private int dp(float value) { return (int)(getResources().getDisplayMetrics().density * value + .5f); }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private void addSpace(LinearLayout parent, int height) {
        View space = new View(this);
        parent.addView(space, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private Button button(String caption, boolean primary) {
        Button b = new Button(this);
        b.setText(caption);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? BG : TEXT);
        b.setBackgroundTintList(ColorStateList.valueOf(primary ? ACCENT : CARD));
        b.setPadding(dp(6), dp(8), dp(6), dp(8));
        return b;
    }

    private void buildInterface() {
        LinearLayout root = vertical();
        root.setBackgroundColor(BG);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(dp(12), dp(12) + sys.top, dp(12), dp(12) + sys.bottom);
            return insets;
        });
        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.addView(root);
        setContentView(scroller);

        TextView title = text("♟  CHESSSTEP", 22, TEXT, true);
        root.addView(title);
        TextView desc = text("Stockfish 19 · ход только по кнопке", 13, MUTED, false);
        root.addView(desc);
        addSpace(root, 12);

        status = text("", 18, TEXT, true);
        root.addView(status);
        subtitle = text("", 13, MUTED, false);
        root.addView(subtitle);
        addSpace(root, 12);

        boardView = new ChessBoardView(this);
        root.addView(boardView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        boardView.onTap(this::handleSquare);
        addSpace(root, 12);

        engineButton = button("♟  Ход Stockfish", true);
        root.addView(engineButton, new LinearLayout.LayoutParams(-1, dp(54)));
        engineButton.setOnClickListener(v -> requestEngineMove());
        addSpace(root, 8);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        root.addView(actions);
        flipButton = button("⇅  Перевернуть", false);
        undoButton = button("↶  Назад", false);
        settingsButton = button("⚙  Настройки", false);
        actions.addView(flipButton, new LinearLayout.LayoutParams(0, dp(51), 1.2f));
        actions.addView(undoButton, new LinearLayout.LayoutParams(0, dp(51), .85f));
        actions.addView(settingsButton, new LinearLayout.LayoutParams(0, dp(51), 1.2f));
        flipButton.setOnClickListener(v -> {
            flipped = !flipped;
            save();
            updateUi();
        });
        undoButton.setOnClickListener(v -> undo());
        settingsButton.setOnClickListener(v -> openSettings());
        addSpace(root, 10);

        Button fresh = button("Новая партия", false);
        root.addView(fresh, new LinearLayout.LayoutParams(-1, dp(46)));
        fresh.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Начать новую партию?")
                .setMessage("Текущие ходы будут удалены.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Начать", (d, which) -> newGame())
                .show());
        addSpace(root, 10);
        history = text("", 13, MUTED, false);
        root.addView(history);
    }

    private String sideName(Side s) { return s == Side.WHITE ? "белых" : "чёрных"; }
    private boolean finished() { return board.isMated() || board.isStaleMate() || board.isDraw(); }

    private void updateUi() {
        if (boardView == null) return;
        List<Move> legal = board.legalMoves();
        Move latest = moves.isEmpty() ? null : new Move(com.github.bhlangonijr.chesslib.Square.fromValue(
                moves.get(moves.size()-1).substring(0,2).toUpperCase(Locale.ROOT)),
                com.github.bhlangonijr.chesslib.Square.fromValue(
                moves.get(moves.size()-1).substring(2,4).toUpperCase(Locale.ROOT)));
        boardView.setPosition(board, !flipped, selected, legal, latest);
        if (board.isMated()) status.setText("Мат · победа " + sideName(board.getSideToMove().flip()));
        else if (board.isStaleMate()) status.setText("Пат · ничья");
        else if (board.isDraw()) status.setText("Ничья");
        else status.setText("Ход " + sideName(board.getSideToMove()) + (board.isKingAttacked() ? " · шах" : ""));

        if (thinking) subtitle.setText("Stockfish рассчитывает ход…");
        else if (finished()) subtitle.setText("Партия окончена. Можно отменить ход или начать новую.");
        else if (manualMode) subtitle.setText("Ручной режим · за обе стороны можно ходить самому");
        else subtitle.setText("Автоматический режим · Stockfish играет за " + sideName(engineSide));
        boolean enabled = !thinking && !finished() && engineSide == board.getSideToMove() && engine.isInstalled();
        engineButton.setEnabled(enabled);
        engineButton.setText(thinking ? "Движок думает…" : "♟  Ход Stockfish");
        undoButton.setEnabled(!moves.isEmpty() || thinking);
        if (!engine.isInstalled()) subtitle.setText("В APK отсутствует Stockfish — проверь сборку");
        history.setText(moves.isEmpty() ? "Пока нет ходов" : "Ходы (UCI): " + String.join(" ", moves));
    }

    private static String toUci(Move m) {
        String s = m.getFrom().toString().toLowerCase(Locale.ROOT)
                 + m.getTo().toString().toLowerCase(Locale.ROOT);
        Piece promotion = m.getPromotion();
        if (promotion != null && promotion != Piece.NONE) {
            String n = promotion.name();
            if (n.endsWith("QUEEN")) s += "q";
            else if (n.endsWith("ROOK")) s += "r";
            else if (n.endsWith("BISHOP")) s += "b";
            else if (n.endsWith("KNIGHT")) s += "n";
        }
        return s;
    }

    private Move findLegal(String uci) {
        for (Move m : board.legalMoves()) if (toUci(m).equalsIgnoreCase(uci)) return m;
        return null;
    }

    private void handleSquare(String square) {
        if (thinking || finished() || (!manualMode && board.getSideToMove() == engineSide)) return;
        if (selected != null) {
            List<Move> candidates = new ArrayList<>();
            for (Move m : board.legalMoves()) if (m.getFrom().toString().equalsIgnoreCase(selected)
                    && m.getTo().toString().equalsIgnoreCase(square)) candidates.add(m);
            if (candidates.size() == 1) { commit(candidates.get(0)); return; }
            if (candidates.size() > 1) { promote(candidates); return; }
        }
        selected = null;
        for (Move m : board.legalMoves()) if (m.getFrom().toString().equalsIgnoreCase(square)) {
            selected = square;
            break;
        }
        updateUi();
    }

    private void promote(List<Move> choices) {
        String[] names = {"Ферзь", "Ладья", "Слон", "Конь"};
        String[] codes = {"q", "r", "b", "n"};
        new AlertDialog.Builder(this)
                .setTitle("Выбери фигуру для превращения")
                .setItems(names, (d, index) -> {
                    for (Move m : choices) if (toUci(m).endsWith(codes[index])) { commit(m); return; }
                })
                .show();
    }

    private void commit(Move move) {
        if (thinking || finished() || !board.isMoveLegal(move, true)) return;
        // Chesslib validates castling, en passant, check, and promotion.
        board.doMove(move);
        moves.add(toUci(move));
        selected = null;
        save();
        updateUi();
        if (!manualMode && !finished() && board.getSideToMove() == engineSide) requestEngineMove();
    }

    private void requestEngineMove() {
        if (thinking || finished() || board.getSideToMove() != engineSide) return;
        if (!engine.isInstalled()) {
            new AlertDialog.Builder(this).setMessage("Встроенный движок не найден в APK.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        thinking = true;
        selected = null;
        final String expectedFen = board.getFen();
        final long serial = ++requestSerial;
        updateUi();
        engine.request(String.join(" ", moves), skillLevel, eloMode, targetElo,
                threads, hashMb, thinkMs, (best, error) -> {
                    if (serial != requestSerial || !expectedFen.equals(board.getFen())) return;
                    thinking = false;
                    if (error != null) {
                        updateUi();
                        new AlertDialog.Builder(this).setTitle("Ошибка движка")
                                .setMessage(error).setPositiveButton("OK", null).show();
                        return;
                    }
                    Move move = best == null ? null : findLegal(best);
                    if (move == null) {
                        updateUi();
                        new AlertDialog.Builder(this).setMessage("Stockfish вернул недопустимый ход: " + best)
                                .setPositiveButton("OK", null).show();
                    } else commit(move);
                });
    }

    private void stopEngine() {
        ++requestSerial;
        thinking = false;
        engine.stop();
    }

    private void undo() {
        stopEngine();
        if (!moves.isEmpty()) {
            board.undoMove();
            moves.remove(moves.size()-1);
        }
        selected = null;
        save();
        updateUi();
        // No surprise automatic move after undo. The user can continue or press the button.
    }

    private void newGame() {
        stopEngine();
        board = new Board();
        moves.clear();
        selected = null;
        save();
        updateUi();
        // If the engine is White in auto mode, start from the initial position.
        if (!manualMode && engineSide == Side.WHITE) requestEngineMove();
    }

    private SeekBar seek(LinearLayout parent, String name, int progress, int maximum,
                         java.util.function.IntFunction<String> formatter) {
        TextView label = text(name + ": " + formatter.apply(progress), 14, TEXT, false);
        parent.addView(label);
        SeekBar bar = new SeekBar(this);
        bar.setMax(maximum);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        parent.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                label.setText(name + ": " + formatter.apply(value));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        return bar;
    }

    private void openSettings() {
        if (thinking) stopEngine();
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(10), dp(20), dp(2));
        TextView modeTitle = text("Режим игры", 15, TEXT, true);
        content.addView(modeTitle);
        CheckBox manual = new CheckBox(this);
        manual.setText("Ход движка только по кнопке");
        manual.setTextColor(TEXT);
        manual.setChecked(manualMode);
        content.addView(manual);
        addSpace(content, 8);
        content.addView(text("За какую сторону играет Stockfish?", 15, TEXT, true));
        RadioGroup side = new RadioGroup(this);
        side.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton white = new RadioButton(this);
        white.setId(View.generateViewId());
        white.setText("Белые");
        white.setTextColor(TEXT);
        side.addView(white);
        RadioButton black = new RadioButton(this);
        black.setId(View.generateViewId());
        black.setText("Чёрные");
        black.setTextColor(TEXT);
        side.addView(black);
        side.check(engineSide == Side.BLACK ? black.getId() : white.getId());
        content.addView(side);
        addSpace(content, 8);
        CheckBox elo = new CheckBox(this);
        elo.setText("Ограничение силы по Elo (вместо уровня)");
        elo.setTextColor(TEXT);
        elo.setChecked(eloMode);
        content.addView(elo);
        SeekBar skill = seek(content, "Сила (Skill Level)", skillLevel, 20, x -> x + "/20");
        SeekBar eloSlider = seek(content, "Elo", (targetElo-1320)/10, 187,
                x -> String.valueOf(1320 + x*10));
        eloSlider.setEnabled(eloMode);
        skill.setEnabled(!eloMode);
        elo.setOnCheckedChangeListener((btn, checked) -> {
            eloSlider.setEnabled(checked);
            skill.setEnabled(!checked);
        });
        SeekBar think = seek(content, "Время на ход", thinkMs/100-1, 99,
                x -> String.format(Locale.ROOT,"%.1f с", (x+1)/10f));
        SeekBar cores = seek(content, "Потоки", threads-1, 3, x -> String.valueOf(x+1));
        int[] hashes = {16, 32, 64, 128, 256};
        int hashIndex = 0;
        for (int i=0; i<hashes.length; i++) if (hashes[i]==hashMb) hashIndex = i;
        SeekBar hash = seek(content, "Память Hash", hashIndex, 4,
                x -> hashes[x] + " МБ");

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(CARD);
        scroll.addView(content);
        new AlertDialog.Builder(this)
                .setTitle("Настройки Stockfish")
                .setView(scroll)
                .setNegativeButton("Отмена", (d, n) -> updateUi())
                .setPositiveButton("Сохранить", (d, n) -> {
                    manualMode = manual.isChecked();
                    engineSide = side.getCheckedRadioButtonId() == white.getId() ? Side.WHITE : Side.BLACK;
                    eloMode = elo.isChecked();
                    skillLevel = skill.getProgress();
                    targetElo = 1320 + eloSlider.getProgress()*10;
                    thinkMs = (think.getProgress()+1)*100;
                    threads = cores.getProgress()+1;
                    hashMb = hashes[hash.getProgress()];
                    selected = null;
                    save();
                    updateUi();
                    if (!manualMode && !finished() && engineSide == board.getSideToMove()) requestEngineMove();
                }).show();
        updateUi();
    }

    @Override protected void onDestroy() {
        if (engine != null) engine.close();
        super.onDestroy();
    }
}
