package ru.maxim.chessstep;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** A request/response UCI adapter. No pondering; no work between button presses. */
public final class StockfishEngine {
    public interface Callback { void finished(String bestMove, String error); }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicInteger generation = new AtomicInteger();
    private final File enginePath;
    private volatile Process activeProcess;

    public StockfishEngine(Context context) {
        enginePath = new File(context.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
    }

    public boolean isInstalled() { return enginePath.isFile(); }

    public void stop() {
        generation.incrementAndGet();
        Process p = activeProcess;
        if (p != null) p.destroy();
    }

    public void close() {
        stop();
        worker.shutdownNow();
    }

    public void request(String moveHistory, int skill, boolean limitElo, int elo,
                        int threads, int hashMb, int thinkMs, Callback callback) {
        stop();
        final int requestId = generation.get();
        if (!isInstalled()) {
            ui.post(() -> { if (requestId == generation.get())
                callback.finished(null, "Файл Stockfish отсутствует в APK."); });
            return;
        }
        worker.execute(() -> {
            Process p = null;
            String best = null;
            String error = null;
            try {
                p = new ProcessBuilder(enginePath.getAbsolutePath())
                        .redirectErrorStream(true)
                        .start();
                activeProcess = p;
                if (requestId != generation.get()) return;
                try (BufferedReader input = new BufferedReader(new InputStreamReader(
                            p.getInputStream(), StandardCharsets.UTF_8));
                     BufferedWriter output = new BufferedWriter(new OutputStreamWriter(
                            p.getOutputStream(), StandardCharsets.UTF_8))) {
                    send(output, "uci");
                    waitFor(input, "uciok", requestId);
                    send(output, "setoption name Threads value " + threads);
                    send(output, "setoption name Hash value " + hashMb);
                    send(output, "setoption name UCI_LimitStrength value " + (limitElo ? "true" : "false"));
                    send(output, "setoption name Skill Level value " + skill);
                    if (limitElo) send(output, "setoption name UCI_Elo value " + elo);
                    send(output, "isready");
                    waitFor(input, "readyok", requestId);
                    // Full history preserves draw/repetition rules after manual overrides.
                    send(output, moveHistory.isEmpty() ? "position startpos"
                            : "position startpos moves " + moveHistory);
                    send(output, "go movetime " + thinkMs);
                    String line;
                    while (requestId == generation.get() && (line = input.readLine()) != null) {
                        if (line.startsWith("bestmove ")) {
                            String[] fields = line.split("\\s+");
                            if (fields.length >= 2 && !fields[1].equals("(none)")) best = fields[1];
                            break;
                        }
                        if (line.contains("CRITICAL ERROR")) throw new IOException(line);
                    }
                    if (best == null && requestId == generation.get()) {
                        error = "Движок не вернул ход. Проверь настройки и сборку.";
                    }
                }
            } catch (Exception ex) {
                if (requestId == generation.get())
                    error = "Ошибка Stockfish: " + ex.getClass().getSimpleName() + ": " + ex.getMessage();
            } finally {
                if (p != null) p.destroy();
                if (activeProcess == p) activeProcess = null;
                final String result = best;
                final String failure = error;
                ui.post(() -> { if (requestId == generation.get()) callback.finished(result, failure); });
            }
        });
    }

    private static void send(BufferedWriter writer, String command) throws IOException {
        writer.write(command);
        writer.newLine();
        writer.flush();
    }

    private void waitFor(BufferedReader input, String token, int id) throws IOException {
        String line;
        while (id == generation.get() && (line = input.readLine()) != null) {
            if (line.trim().equals(token)) return;
            if (line.contains("CRITICAL ERROR")) throw new IOException(line);
        }
        throw new IOException("Stockfish завершился, не ответив: " + token);
    }
}
