package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.git.Commit;

import java.util.List;

/**
 * Where the switch to one way of one job in one component stands at the newest sample, judged with this
 * {@code patience}. {@code shares} are the percent of the component's types on the way, from the sample it was born
 * in; {@code sinceOrdinal} and {@code sinceCommit} name the first sample of the quiet stretch of a stalled way, and
 * are null for any other state.
 */
public record Migration(int patience, String component, String concern, String family, MigrationState state,
                        Integer sinceOrdinal, Commit sinceCommit, List<Double> shares) {

    /** The patience of the list that the page and the summary lead with. */
    public static final int HEADLINE_PATIENCE = 3;

    public Migration {
        shares = List.copyOf(shares);
    }

    /** The migration whose quiet stretch began at the change that {@code sinceSha} names, as a file names it. */
    public static Migration of(String repository, int patience, String component, String concern, String family,
                               MigrationState state, Integer sinceOrdinal, String sinceSha, List<Double> shares) {
        return new Migration(patience, component, concern, family, state, sinceOrdinal,
                sinceSha == null ? null : new Commit(repository, sinceSha), shares);
    }

    /** The full object name of the first quiet change; null unless the way is stalled. */
    public String sinceSha() {
        return sinceCommit == null ? null : sinceCommit.sha();
    }
}
