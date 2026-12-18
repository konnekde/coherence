package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.history.HistoryResult;

/** One file of the history report: its name and its content. */
public interface HistoryFile {

    String name();

    String render(HistoryResult history);
}
