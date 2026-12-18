package tech.konnek.coherence;

/**
 * The words the tool counts as suppressions. They are spelled in two parts because the text ban of checkstyle.xml
 * stops any source line that holds them whole, and these tests only feed them to the tool.
 */
public final class SuppressionWords {

    public static final String ANNOTATION = "@Suppress" + "Warnings";

    public static final String NO_PMD = "NO" + "PMD";

    public static final String CHECKSTYLE_OFF = "CHECKSTYLE:" + "OFF";

    private SuppressionWords() {
    }
}
