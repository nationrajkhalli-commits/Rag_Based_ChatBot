package com.shopassist.rag.embedding;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * BERT WordPiece tokenizer used by Xenova/all-MiniLM-L6-v2 (uncased).
 * This is the same vocabulary and tokenization the lecture embedding model expects.
 */
public class BertWordPieceTokenizer {

    private static final int MAX_CHARS_PER_WORD = 100;
    private static final String UNK = "[UNK]";
    private static final String CLS = "[CLS]";
    private static final String SEP = "[SEP]";

    private final Map<String, Integer> vocab;
    private final int unkId;
    private final int clsId;
    private final int sepId;
    private final int maxSequenceLength;

    public BertWordPieceTokenizer(Reader vocabReader, int maxSequenceLength) throws IOException {
        this.vocab = loadVocab(vocabReader);
        this.unkId = required(UNK);
        this.clsId = required(CLS);
        this.sepId = required(SEP);
        this.maxSequenceLength = maxSequenceLength;
    }

    public Tokenized encode(String text) {
        List<String> pieces = wordPiece(basicTokenize(text == null ? "" : text));
        int budget = maxSequenceLength - 2;
        if (budget < 1) {
            throw new IllegalArgumentException("maxSequenceLength must be at least 2.");
        }
        if (pieces.size() > budget) {
            pieces = pieces.subList(0, budget);
        }

        long[] ids = new long[pieces.size() + 2];
        long[] mask = new long[ids.length];
        long[] types = new long[ids.length];
        ids[0] = clsId;
        mask[0] = 1L;
        for (int i = 0; i < pieces.size(); i++) {
            ids[i + 1] = idOf(pieces.get(i));
            mask[i + 1] = 1L;
        }
        ids[ids.length - 1] = sepId;
        mask[mask.length - 1] = 1L;
        return new Tokenized(ids, mask, types);
    }

    List<String> basicTokenize(String text) {
        String cleaned = tokenizeChineseChars(cleanText(text));
        List<String> words = whitespaceTokenize(cleaned);
        List<String> split = new ArrayList<String>();
        for (int i = 0; i < words.size(); i++) {
            String token = stripAccents(words.get(i).toLowerCase(Locale.ROOT));
            split.addAll(splitOnPunctuation(token));
        }
        StringBuilder rejoined = new StringBuilder();
        for (int i = 0; i < split.size(); i++) {
            if (i > 0) {
                rejoined.append(' ');
            }
            rejoined.append(split.get(i));
        }
        return whitespaceTokenize(rejoined.toString());
    }

    List<String> wordPiece(List<String> words) {
        List<String> output = new ArrayList<String>();
        for (int w = 0; w < words.size(); w++) {
            String token = words.get(w);
            if (token.length() > MAX_CHARS_PER_WORD) {
                output.add(UNK);
                continue;
            }
            boolean bad = false;
            int start = 0;
            List<String> subTokens = new ArrayList<String>();
            while (start < token.length()) {
                int end = token.length();
                String current = null;
                while (start < end) {
                    String piece = token.substring(start, end);
                    if (start > 0) {
                        piece = "##" + piece;
                    }
                    if (vocab.containsKey(piece)) {
                        current = piece;
                        break;
                    }
                    end--;
                }
                if (current == null) {
                    bad = true;
                    break;
                }
                subTokens.add(current);
                start = end;
            }
            if (bad) {
                output.add(UNK);
            } else {
                output.addAll(subTokens);
            }
        }
        return output;
    }

    private int idOf(String token) {
        Integer id = vocab.get(token);
        return id == null ? unkId : id.intValue();
    }

    private int required(String token) {
        Integer id = vocab.get(token);
        if (id == null) {
            throw new IllegalStateException("Vocabulary is missing " + token);
        }
        return id.intValue();
    }

    private static Map<String, Integer> loadVocab(Reader vocabReader) throws IOException {
        Map<String, Integer> vocab = new HashMap<String, Integer>();
        BufferedReader reader = new BufferedReader(vocabReader);
        String line;
        int id = 0;
        while ((line = reader.readLine()) != null) {
            if (id == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            vocab.put(line, Integer.valueOf(id));
            id++;
        }
        return vocab;
    }

    static String cleanText(String text) {
        StringBuilder cleaned = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            if (codePoint != 0 && codePoint != 0xFFFD && !isControl(codePoint)) {
                if (isWhitespace(codePoint)) {
                    cleaned.append(' ');
                } else {
                    cleaned.appendCodePoint(codePoint);
                }
            }
            i += Character.charCount(codePoint);
        }
        return cleaned.toString();
    }

    static String tokenizeChineseChars(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            if (isChineseChar(codePoint)) {
                out.append(' ');
                out.appendCodePoint(codePoint);
                out.append(' ');
            } else {
                out.appendCodePoint(codePoint);
            }
            i += Character.charCount(codePoint);
        }
        return out.toString();
    }

    static String stripAccents(String token) {
        String normalized = Normalizer.normalize(token, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (Character.getType(ch) != Character.NON_SPACING_MARK) {
                out.append(ch);
            }
        }
        return out.toString();
    }

    static List<String> splitOnPunctuation(String token) {
        List<String> output = new ArrayList<String>();
        StringBuilder current = null;
        for (int i = 0; i < token.length(); ) {
            int codePoint = token.codePointAt(i);
            if (isPunctuation(codePoint)) {
                output.add(new String(Character.toChars(codePoint)));
                current = null;
            } else {
                if (current == null) {
                    current = new StringBuilder();
                    output.add(null);
                }
                current.appendCodePoint(codePoint);
                output.set(output.size() - 1, current.toString());
            }
            i += Character.charCount(codePoint);
        }
        return output;
    }

    static List<String> whitespaceTokenize(String text) {
        List<String> tokens = new ArrayList<String>();
        int start = -1;
        for (int i = 0; i <= text.length(); i++) {
            boolean boundary = i == text.length() || isWhitespace(text.charAt(i));
            if (!boundary && start < 0) {
                start = i;
            } else if (boundary && start >= 0) {
                tokens.add(text.substring(start, i));
                start = -1;
            }
        }
        return tokens;
    }

    static boolean isWhitespace(int codePoint) {
        if (codePoint == ' ' || codePoint == '\t' || codePoint == '\n' || codePoint == '\r') {
            return true;
        }
        return Character.getType(codePoint) == Character.SPACE_SEPARATOR;
    }

    static boolean isControl(int codePoint) {
        if (codePoint == '\t' || codePoint == '\n' || codePoint == '\r') {
            return false;
        }
        int type = Character.getType(codePoint);
        return type == Character.CONTROL
                || type == Character.FORMAT
                || type == Character.PRIVATE_USE
                || type == Character.SURROGATE
                || type == Character.UNASSIGNED;
    }

    static boolean isPunctuation(int codePoint) {
        if ((codePoint >= 33 && codePoint <= 47)
                || (codePoint >= 58 && codePoint <= 64)
                || (codePoint >= 91 && codePoint <= 96)
                || (codePoint >= 123 && codePoint <= 126)) {
            return true;
        }
        int type = Character.getType(codePoint);
        return type == Character.CONNECTOR_PUNCTUATION
                || type == Character.DASH_PUNCTUATION
                || type == Character.START_PUNCTUATION
                || type == Character.END_PUNCTUATION
                || type == Character.INITIAL_QUOTE_PUNCTUATION
                || type == Character.FINAL_QUOTE_PUNCTUATION
                || type == Character.OTHER_PUNCTUATION;
    }

    static boolean isChineseChar(int codePoint) {
        return (codePoint >= 0x4E00 && codePoint <= 0x9FFF)
                || (codePoint >= 0x3400 && codePoint <= 0x4DBF)
                || (codePoint >= 0x20000 && codePoint <= 0x2A6DF)
                || (codePoint >= 0x2A700 && codePoint <= 0x2B73F)
                || (codePoint >= 0x2B740 && codePoint <= 0x2B81F)
                || (codePoint >= 0x2B820 && codePoint <= 0x2CEAF)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0x2F800 && codePoint <= 0x2FA1F);
    }

    public static final class Tokenized {
        private final long[] ids;
        private final long[] attentionMask;
        private final long[] tokenTypeIds;

        public Tokenized(long[] ids, long[] attentionMask, long[] tokenTypeIds) {
            this.ids = ids;
            this.attentionMask = attentionMask;
            this.tokenTypeIds = tokenTypeIds;
        }

        public long[] getIds() {
            return ids;
        }

        public long[] getAttentionMask() {
            return attentionMask;
        }

        public long[] getTokenTypeIds() {
            return tokenTypeIds;
        }
    }
}
