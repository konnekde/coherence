package tech.konnek.coherence.modules.git.internal;

import tech.konnek.coherence.modules.git.*;

import java.time.Instant;
import java.util.*;

/**
 * Reads the output of {@code git log --first-parent -m --numstat -M -z} with the format
 * {@code %x01%H%x02%ct%x02%s}: every change starts with a mark, its sha, a second mark, its committer time in
 * seconds since the epoch, a second mark and its subject, ends the header with a NUL and lists one
 * {@code added TAB deleted TAB path} entry per file, a renamed file as
 * {@code added TAB deleted TAB NUL old NUL new}.
 */
final class LogParser {

    /** The format that {@link #parse} reads. */
    static final String FORMAT = "--format=%x01%H%x02%ct%x02%s";

    private static final String CHANGE_MARK = "\u0001";

    private static final String SUBJECT_MARK = "\u0002";

    private static final String NUL = "\0";

    private static final String NO_LINES = "-";

    private LogParser() {
    }

    /** The changes of the log, oldest first, numbered from 1; {@code command} names the git run in an error. */
    static List<ChangeUnit> parse(String repository, String log, String command) {
        if (!log.isEmpty() && !log.startsWith(CHANGE_MARK)) {
            throw new GitOutputException(command);
        }
        final String[] changes = log.split(CHANGE_MARK);
        final List<ChangeUnit> units = new ArrayList<>();
        try {
            for (int index = changes.length - 1; index >= 1; index--) {
                units.add(unit(repository, units.size() + 1, changes[index]));
            }
        } catch (NumberFormatException | NoSuchElementException | IndexOutOfBoundsException e) {
            throw new GitOutputException(command);
        }
        return units;
    }

    private static ChangeUnit unit(String repository, int ordinal, String change) {
        final int headerEnd = change.indexOf(NUL);
        final String[] header = change.substring(0, headerEnd).split(SUBJECT_MARK, 3);
        final String entries = change.substring(headerEnd + 1).stripLeading();
        final Iterator<String> tokens = entries.isEmpty() ? Collections.emptyIterator()
                : Arrays.asList(entries.split(NUL)).iterator();
        final List<FileChange> files = new ArrayList<>();
        while (tokens.hasNext()) {
            final String[] counts = tokens.next().split("\t", 3);
            if (counts[2].isEmpty()) {
                final String oldPath = tokens.next();
                files.add(fileChange(counts, tokens.next(), oldPath));
            } else {
                files.add(fileChange(counts, counts[2], null));
            }
        }
        return new ChangeUnit(ordinal, new Commit(repository, header[0]),
                Instant.ofEpochSecond(Long.parseLong(header[1])), header[2], files);
    }

    private static FileChange fileChange(String[] counts, String path, String oldPath) {
        final boolean binary = NO_LINES.equals(counts[0]);
        return new FileChange(path, oldPath, binary ? 0 : Integer.parseInt(counts[0]),
                binary ? 0 : Integer.parseInt(counts[1]), binary);
    }
}
