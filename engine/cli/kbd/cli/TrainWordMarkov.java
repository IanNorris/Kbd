package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import kbd.words.WordMarkov;

/** Trains a bounded next-word model from local UTF-8 prose, one document per line. */
public final class TrainWordMarkov {
    private static final int MIN_WORD_COUNT = 3;
    private static final int MIN_TRANSITION_COUNT = 2;
    private static final int ONE_WORD_ROWS = 15_000;
    private static final int TWO_WORD_ROWS = 60_000;
    private static final int ONE_WORD_EDGES = 120_000;
    private static final int TWO_WORD_EDGES = 320_000;
    private static final int ID_BITS = 16;
    private static final int ID_MASK = 0xffff;
    private static final int USAGE_ERROR = 2;
    private static final int TRAINING_ERROR = 1;
    private static final Comparator<Row> USEFUL_FIRST = Comparator
            .comparingInt((Row row) -> row.counts[0]).reversed()
            .thenComparing(Comparator.comparingInt((Row row) -> row.total).reversed())
            .thenComparing((left, right) -> Integer.compareUnsigned(left.key, right.key));

    private TrainWordMarkov() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 2) {
            error.println("Usage: kbd.cli.TrainWordMarkov OUTPUT INPUT [INPUT...]");
            return USAGE_ERROR;
        }
        try {
            Path destination = Paths.get(args[0]).toAbsolutePath().normalize();
            Corpus corpus = new Corpus();
            List<Path> sources = new ArrayList<>();
            for (int index = 1; index < args.length; index++) {
                Path source = Paths.get(args[index]);
                if (Files.exists(destination) && Files.isSameFile(destination, source)) {
                    throw new IOException("Output must differ from input: " + source);
                }
                sources.add(source);
                long before = corpus.tokens;
                read(source, corpus::observe);
                output.printf(Locale.ROOT, "%s: %d word tokens%n", source, corpus.tokens - before);
            }
            if (corpus.tokens == 0) throw new IOException("No word tokens found in the input");
            List<String> vocabulary = corpus.vocabulary();
            WordMarkov model = build(vocabulary, sources);
            TrainingFiles.save(destination, model::write);
            output.printf(Locale.ROOT, "Wrote %s with %d contexts from %d vocabulary terms and %d tokens%n",
                    destination, model.contextCount(), vocabulary.size(), corpus.tokens);
            return 0;
        } catch (IOException | IllegalArgumentException | ArithmeticException | SecurityException failure) {
            error.println("Could not train word Markov model: " + failure.getMessage());
            return TRAINING_ERROR;
        }
    }

    private static void read(Path source, Consumer<List<String>> consumer) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) WordSequences.each(line, consumer);
        }
    }

    private static WordMarkov build(List<String> vocabulary, List<Path> sources) throws IOException {
        Map<String, Integer> ids = new HashMap<>();
        for (int index = 0; index < vocabulary.size(); index++) ids.put(vocabulary.get(index), index + 1);
        TransitionCounts transitions = new TransitionCounts();
        for (Path source : sources) read(source, sequence -> observe(sequence, ids, transitions));
        long[] keys = transitions.keys();
        Arrays.sort(keys);
        PriorityQueue<Row> singles = new PriorityQueue<>(USEFUL_FIRST.reversed());
        PriorityQueue<Row> pairs = new PriorityQueue<>(USEFUL_FIRST.reversed());
        TopContinuations top = new TopContinuations();
        for (int start = 0; start < keys.length;) {
            int context = (int) (keys[start] >>> ID_BITS);
            int end = start;
            top.reset();
            while (end < keys.length && (int) (keys[end] >>> ID_BITS) == context) {
                long transition = keys[end++];
                top.offer((int) transition & ID_MASK, transitions.get(transition));
            }
            if (top.size > 0) {
                Row row = top.row(context);
                if ((context >>> ID_BITS) == 0) retain(singles, ONE_WORD_ROWS, row);
                else retain(pairs, TWO_WORD_ROWS, row);
            }
            start = end;
        }
        List<Row> retained = limitedEdges(singles, ONE_WORD_EDGES);
        retained.addAll(limitedEdges(pairs, TWO_WORD_EDGES));
        retained.sort((left, right) -> Integer.compareUnsigned(left.key, right.key));
        return pack(vocabulary, retained);
    }

    private static void observe(List<String> sequence, Map<String, Integer> ids, TransitionCounts transitions) {
        int previous = 0;
        int last = 0;
        for (String word : sequence) {
            int id = ids.getOrDefault(word, 0);
            if (last != 0 && id != 0) {
                transitions.increment(transitionKey(0, last, id));
                if (previous != 0) transitions.increment(transitionKey(previous, last, id));
            }
            previous = last;
            last = id;
        }
    }

    private static long transitionKey(int previous, int last, int word) {
        return (Integer.toUnsignedLong(WordMarkov.contextKey(previous, last)) << ID_BITS) | word;
    }

    private static void retain(PriorityQueue<Row> queue, int limit, Row row) {
        if (queue.size() < limit) queue.add(row);
        else if (USEFUL_FIRST.compare(row, queue.element()) < 0) {
            queue.remove();
            queue.add(row);
        }
    }

    private static List<Row> limitedEdges(PriorityQueue<Row> queue, int limit) {
        List<Row> sorted = new ArrayList<>(queue);
        sorted.sort(USEFUL_FIRST);
        int rows = 0;
        int edges = 0;
        while (rows < sorted.size() && edges + sorted.get(rows).words.length <= limit) {
            edges += sorted.get(rows++).words.length;
        }
        return new ArrayList<>(sorted.subList(0, rows));
    }

    private static WordMarkov pack(List<String> vocabulary, List<Row> rows) throws IOException {
        int[] keys = new int[rows.size()];
        int[] totals = new int[rows.size()];
        int[] starts = new int[rows.size() + 1];
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            keys[index] = row.key;
            totals[index] = row.total;
            starts[index + 1] = starts[index] + row.words.length;
        }
        int edges = starts[rows.size()];
        int[] words = new int[edges];
        int[] counts = new int[edges];
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            System.arraycopy(row.words, 0, words, starts[index], row.words.length);
            System.arraycopy(row.counts, 0, counts, starts[index], row.counts.length);
        }
        return WordMarkov.pack(vocabulary, keys, totals, starts, words, counts);
    }

    private static final class Corpus {
        final Map<String, Integer> counts = new HashMap<>();
        long tokens;

        void observe(List<String> sentence) {
            for (String word : sentence) counts.merge(word, 1, Math::addExact);
            tokens += sentence.size();
        }

        List<String> vocabulary() {
            List<String> words = counts.entrySet().stream()
                    .filter(entry -> entry.getValue() >= MIN_WORD_COUNT)
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                            .thenComparing(Map.Entry.comparingByKey()))
                    .limit(WordMarkov.MAX_VOCABULARY)
                    .map(Map.Entry::getKey)
                    .sorted()
                    .collect(Collectors.toList());
            counts.clear();
            return words;
        }
    }

    private static final class Row {
        final int key;
        final int total;
        final int[] words;
        final int[] counts;

        Row(int key, int total, int[] words, int[] counts) {
            this.key = key;
            this.total = total;
            this.words = words;
            this.counts = counts;
        }
    }

    private static final class TopContinuations {
        final int[] words = new int[WordMarkov.MAX_NEXT];
        final int[] counts = new int[WordMarkov.MAX_NEXT];
        int size;
        int total;

        void reset() {
            size = 0;
            total = 0;
        }

        void offer(int word, int count) {
            total = Math.addExact(total, count);
            if (count < MIN_TRANSITION_COUNT) return;
            // Incoming word IDs are sorted, so equal counts already arrive in lexical order.
            int position = size;
            while (position > 0 && count > counts[position - 1]) position--;
            if (position == words.length) return;
            size = Math.min(size + 1, words.length);
            for (int index = size - 1; index > position; index--) {
                words[index] = words[index - 1];
                counts[index] = counts[index - 1];
            }
            words[position] = word;
            counts[position] = count;
        }

        Row row(int key) {
            return new Row(key, total, Arrays.copyOf(words, size), Arrays.copyOf(counts, size));
        }
    }
}
