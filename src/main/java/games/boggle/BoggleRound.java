package games.boggle;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** One timed match. Rivals play independently and shared words cancel when the round closes. */
final class BoggleRound {
    static final long DURATION_MS = 180_000;

    enum Rival {
        EASY("Easy", 5, 11_000, 5_000, 1),
        MEDIUM("Medium", 7, 6_500, 4_000, 2),
        HARD("Hard", 17, 3_500, 3_000, 4);

        final String label;
        final int maxLetters, delayMs, jitterMs, choices;

        Rival(String label, int maxLetters, int delayMs, int jitterMs, int choices) {
            this.label = label;
            this.maxLetters = maxLetters;
            this.delayMs = delayMs;
            this.jitterMs = jitterMs;
            this.choices = choices;
        }

        @Override public String toString() { return label; }
    }

    enum Submission { ACCEPTED, SHORT, UNKNOWN, NO_PATH, REPEAT, CLOSED }

    final BoggleBoard board;
    private final WordBook book;
    private final Rival rival;
    private final Random random;
    private final List<String> candidates;
    private final Set<String> humanWords = new LinkedHashSet<>();
    private final Set<String> rivalWords = new LinkedHashSet<>();
    private long nextFindMs;
    private long elapsedMs;

    BoggleRound(BoggleBoard board, WordBook book, Rival rival, Random random) {
        this.board = board;
        this.book = book;
        this.rival = rival;
        this.random = random;
        candidates = book.candidates(board, rival.maxLetters);
        Collections.shuffle(candidates, random);
        nextFindMs = nextDelay();
    }

    /** Processes each scheduled rival discovery before the time limit, even after a delayed UI tick. */
    void advance(long elapsed) {
        if (finished()) return;
        elapsedMs = Math.max(elapsedMs, Math.min(DURATION_MS, elapsed));
        while (!candidates.isEmpty() && nextFindMs <= elapsedMs && nextFindMs < DURATION_MS) {
            int best = candidates.size() - 1;
            for (int i = best - 1; i >= Math.max(0, candidates.size() - rival.choices); i--)
                if (points(candidates.get(i)) > points(candidates.get(best))) best = i;
            rivalWords.add(candidates.remove(best));
            nextFindMs += nextDelay();
        }
    }

    private long nextDelay() { return rival.delayMs + random.nextInt(rival.jitterMs); }

    Submission submit(String input) {
        if (finished()) return Submission.CLOSED;
        String word = input.strip().toUpperCase(Locale.ROOT);
        if (word.length() < 3) return Submission.SHORT;
        if (!book.contains(word)) return Submission.UNKNOWN;
        if (humanWords.contains(word)) return Submission.REPEAT;
        if (board.pathFor(word).length == 0) return Submission.NO_PATH;
        humanWords.add(word);
        return Submission.ACCEPTED;
    }

    boolean finished() { return elapsedMs == DURATION_MS; }
    long remainingMs() { return DURATION_MS - elapsedMs; }
    Set<String> humanWords() { return Collections.unmodifiableSet(humanWords); }
    Set<String> rivalWords() { return Collections.unmodifiableSet(rivalWords); }

    static int points(String word) {
        return switch (word.length()) {
            case 0, 1, 2 -> 0;
            case 3, 4 -> 1;
            case 5 -> 2;
            case 6 -> 3;
            case 7 -> 5;
            default -> 11;
        };
    }

    /** Totals the words found by exactly one side, according to the classic length table. */
    int score(boolean human) {
        Set<String> entries = human ? humanWords : rivalWords;
        Set<String> other = human ? rivalWords : humanWords;
        return entries.stream().filter(word -> !other.contains(word)).mapToInt(BoggleRound::points).sum();
    }
}
