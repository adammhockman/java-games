package games.boggle;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Prefix tree shared by the game's dictionary check and the rival's search. */
final class WordBook {
    private final Node root = new Node();

    static WordBook load() throws IOException {
        InputStream source = WordBook.class.getResourceAsStream("/boggle/words.txt");
        if (source == null) throw new IOException("Missing Boggle dictionary.");
        WordBook book = new WordBook();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
            String word;
            while ((word = reader.readLine()) != null) book.add(word);
        }
        return book;
    }

    void add(String text) {
        String word = text.trim().toUpperCase(Locale.ROOT);
        if (word.length() < 3 || word.length() > 2 * BoggleBoard.COUNT) return;
        for (int i = 0; i < word.length(); i++)
            if (word.charAt(i) < 'A' || word.charAt(i) > 'Z') return;
        Node node = root;
        for (int i = 0; i < word.length(); i++) {
            int letter = word.charAt(i) - 'A';
            if (node.children[letter] == null) node.children[letter] = new Node();
            node = node.children[letter];
        }
        node.word = word;
    }

    boolean contains(String word) {
        Node node = root;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter < 'A' || letter > 'Z') return false;
            node = node.children[letter - 'A'];
            if (node == null) return false;
        }
        return node.word != null;
    }

    /** Searches adjacent dice depth first, abandoning a path as soon as the prefix is absent. */
    List<String> candidates(BoggleBoard board, int maxLetters) {
        Set<String> words = new LinkedHashSet<>();
        for (int cell = 0; cell < BoggleBoard.COUNT; cell++)
            visit(board, cell, root, 0, 0, maxLetters, words);
        return new ArrayList<>(words);
    }

    private void visit(BoggleBoard board, int cell, Node prefix, int used, int length,
                       int maxLetters, Set<String> words) {
        char face = board.face(cell);
        Node node = prefix.children[face - 'A'];
        if (face == 'Q' && node != null) node = node.children['U' - 'A'];
        length += face == 'Q' ? 2 : 1;
        if (node == null || length > maxLetters) return;
        if (node.word != null) words.add(node.word);
        if (length == maxLetters) return;
        used |= 1 << cell;
        for (int next = 0; next < BoggleBoard.COUNT; next++) {
            if ((used & (1 << next)) == 0 && BoggleBoard.neighbors(cell, next))
                visit(board, next, node, used, length, maxLetters, words);
        }
    }

    private static final class Node {
        final Node[] children = new Node[26];
        String word;
    }
}
