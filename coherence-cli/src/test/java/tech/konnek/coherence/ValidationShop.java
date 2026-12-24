package tech.konnek.coherence;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;
import tech.konnek.coherence.modules.validation.*;

import java.util.*;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * A shop whose history is held in memory for validation: changes that touch components of the shop, one file each,
 * and the samples measured along them. Component names are short ({@code orders}); the shop knows their full names.
 */
public final class ValidationShop {

    private static final String PREFIX = "com.acme.shop.modules.";

    private final List<ChangeUnit> units = new ArrayList<>();

    private final List<Sample> samples = new ArrayList<>();

    private final List<Migration> migrations = new ArrayList<>();

    /** The full name of a component of the shop. */
    public static String component(String name) {
        return PREFIX + name;
    }

    /** One change touching the component with this many added lines, and one line in each other component named. */
    public ValidationShop change(String subject, String component, int added, String... alsoTouching) {
        final List<FileChange> files = new ArrayList<>();
        files.add(new FileChange(path(component), null, added, 0, false));
        Arrays.stream(alsoTouching).forEach(other -> files.add(new FileChange(path(other), null, 1, 0, false)));
        units.add(new ChangeUnit(units.size() + 1, InMemoryGitRepository.commit(units.size() + 1),
                InMemoryGitRepository.COMMITTED, subject, files));
        return this;
    }

    private static String path(String component) {
        return "src/main/java/%s%s/Changed.java".formatted(PREFIX.replace('.', '/'), component);
    }

    /**
     * {@code count} changes touching the component, together with {@code churn} added lines, named by
     * {@code subject}, each touching also the other components named.
     */
    public ValidationShop changes(int count, String component, int churn, IntFunction<String> subject,
                                  String... alsoTouching) {
        IntStream.range(0, count).forEach(number -> change(subject.apply(number), component, churn / count,
                alsoTouching));
        return this;
    }

    /** The newest sample is this one, measured at this change. */
    public ValidationShop sample(int ordinal, ComponentMeasures... components) {
        samples.add(HistoryFixtures.ok(ordinal, true, 1.0, 0.5, components));
        return this;
    }

    /** The newest sample is measured at the last change. */
    public ValidationShop sampleAtLastChange(List<ComponentMeasures> components) {
        return sample(units.size(), components.toArray(ComponentMeasures[]::new));
    }

    public ValidationShop migration(Migration migration) {
        migrations.add(migration);
        return this;
    }

    public List<ChangeUnit> units() {
        return List.copyOf(units);
    }

    public HistoryResult history() {
        return HistoryFixtures.history(samples, migrations, List.of());
    }

    public ValidationResult validate() {
        final InMemoryGitRepository git = new InMemoryGitRepository(units.size())
                .tree(1, new InMemorySourceTree().with("pom.xml", "<project/>"));
        return ValidationFactory.validation(git).validate(history(), units, Profiles.minimal());
    }
}
