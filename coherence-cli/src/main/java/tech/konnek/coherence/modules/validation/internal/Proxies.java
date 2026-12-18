package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.change.ChangeTouch;
import tech.konnek.coherence.modules.git.ChangeUnit;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The costs of change that stand for "costly" in a component: what the changes that touched it add up to. */
final class Proxies {

    private static final int KLOC = 1000;

    private static final int MIN_TOUCHING = 10;

    /** A subject such as {@code fix: null check} or {@code Bugfix(orders)!: totals}. */
    private static final Pattern FIX = Pattern.compile("^(fix|bugfix|hotfix)(\\(.+\\))?!?:", Pattern.CASE_INSENSITIVE);

    /** A subject such as {@code feat(orders): add totals}. */
    private static final Pattern CONVENTIONAL = Pattern.compile("^[a-z]+(\\(.+\\))?!?: .", Pattern.CASE_INSENSITIVE);

    private static final int CONVENTIONAL_PERCENT = 60;

    private static final int PERCENT = 100;

    private final Map<String, List<ChangeTouch>> touching;

    private final Map<Integer, String> subjects;

    private final List<ChangeTouch> inScope;

    Proxies(List<ChangeUnit> units, List<ChangeTouch> touches) {
        this(units.stream().collect(Collectors.toMap(ChangeUnit::ordinal, ChangeUnit::subject)),
                touches.stream().filter(ChangeTouch::inScope).toList());
    }

    private Proxies(Map<Integer, String> subjects, List<ChangeTouch> inScope) {
        this.touching = new HashMap<>();
        this.subjects = subjects;
        this.inScope = inScope;
        inScope.forEach(touch -> touch.components()
                .forEach(component -> touching.computeIfAbsent(component, name -> new ArrayList<>()).add(touch)));
    }

    /** The proxies of the changes after the change {@code after} up to the change {@code upTo}. */
    Proxies within(int after, int upTo) {
        return new Proxies(subjects, inScope.stream()
                .filter(touch -> touch.ordinal() > after && touch.ordinal() <= upTo).toList());
    }

    /** How many changes touched the component. */
    int touching(String component) {
        return touching.getOrDefault(component, List.of()).size();
    }

    /** How many components the changes that touched the component touched, on average; null when none did. */
    Double meanSpread(String component) {
        final OptionalDouble mean = touching.getOrDefault(component, List.of()).stream()
                .mapToInt(touch -> touch.components().size()).average();
        return mean.isPresent() ? mean.getAsDouble() : null;
    }

    /** Whether at least 60% of the subjects of all changes follow Conventional Commits, so that a fix can be read. */
    boolean fixesAreReadable() {
        final long conventional = subjects.values().stream().filter(subject -> CONVENTIONAL.matcher(subject).find())
                .count();
        return conventional * PERCENT >= (long) subjects.size() * CONVENTIONAL_PERCENT;
    }

    /**
     * The share of the changes that touched the component whose subject says they fixed something; null when fewer
     * than 10 touched it.
     */
    Double fixShare(String component) {
        final List<ChangeTouch> touches = touching.getOrDefault(component, List.of());
        if (touches.size() < MIN_TOUCHING) {
            return null;
        }
        return (double) touches.stream().filter(touch -> FIX.matcher(subjects.get(touch.ordinal())).find()).count()
                / touches.size();
    }

    /**
     * The lines the changes that touched the component changed in it, per 1000 lines it has, per change; null when
     * none touched it.
     */
    Double churnPerKloc(String component, int lines) {
        final List<ChangeTouch> touches = touching.getOrDefault(component, List.of());
        if (touches.isEmpty()) {
            return null;
        }
        final int churn = touches.stream().mapToInt(touch -> touch.churnByComponent().get(component)).sum();
        return (double) churn / lines * KLOC / touches.size();
    }
}
