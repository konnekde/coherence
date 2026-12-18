package tech.konnek.coherence.modules.validation;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** The values the validation reads per component, seen through the ranks they give the measure it correlates. */
class ProxiesTest {

    private static final int[] LINES = {3000, 1000, 4000, 2000, 8000, 5000, 7000, 6000};

    private static final int[] TOUCHING = {40, 10, 11, 14, 13, 10, 12, 11};

    /** Churn so that component i has 10 * i churn per 1000 lines per change, in no order of size, lines or changes. */
    private static final int[] CHURN = {1200, 200, 1320, 1120, 5200, 3000, 5880, 5280};

    /** Fixes so that the share of fixes rises with i while the number of fixes does not. */
    private static final int[] FIXES = {4, 3, 5, 7, 8, 7, 9, 10};

    private static String name(int index) {
        return "c" + index;
    }

    /** Components c1 to c8 as the arrays above describe them, each measured as {@code measured} says. */
    private static ValidationShop shopOfEight(IntFunction<ComponentMeasures> measured) {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= LINES.length; index++) {
            final int fixes = FIXES[index - 1];
            shop.changes(TOUCHING[index - 1], name(index), CHURN[index - 1],
                    number -> number < fixes ? "fix: bug" : "feat: add");
            components.add(measured.apply(index));
        }
        return shop.sampleAtLastChange(components);
    }

    /** A component of the lines of the arrays above whose fan-out p90 is its number. */
    private static ComponentMeasures degreeRisingWithTheNumber(int index) {
        return MeasuredComponents.sized(ValidationShop.component(name(index)), LINES[index - 1], index);
    }

    private static MeasureVerdict measure(ValidationResult result, String measure) {
        return result.measures().stream().filter(verdict -> verdict.measure().equals(measure)).findFirst()
                .orElseThrow();
    }

    private static ProxyResult proxy(ValidationResult result, String measure, String proxy) {
        return measure(result, measure).proxies().stream().filter(candidate -> candidate.proxy().equals(proxy))
                .findFirst().orElseThrow();
    }

    @Test
    void churn_per_1000_lines_per_change_ranks_the_components_as_a_rising_measure_does() {
        final ValidationResult result = shopOfEight(ProxiesTest::degreeRisingWithTheNumber).validate();

        assertEquals(1.0, proxy(result, "degree", "churn/kLOC").partialRho(), 1e-9);
    }

    @Test
    void the_fix_share_ranks_the_components_by_the_part_of_their_changes_that_fixed_something() {
        final ValidationResult result = shopOfEight(ProxiesTest::degreeRisingWithTheNumber).validate();

        assertEquals(1.0, proxy(result, "degree", "fix share").partialRho(), 1e-9);
    }

    /** Eight components of this many changes each, component i with i fixes, with a fan-out that rises with i. */
    private static ValidationShop shopOfComponentsWithChanges(int touching) {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= 8; index++) {
            final int fixes = index;
            shop.changes(touching, name(index), touching * 10, number -> number < fixes ? "fix: bug" : "feat: add");
            components.add(degreeRisingWithTheNumber(index));
        }
        return shop.sampleAtLastChange(components);
    }

    @ParameterizedTest(name = "{0} changes touching each component: the fix share is available: {1}")
    @CsvSource({"3,false", "9,false", "10,true"})
    void the_fix_share_needs_at_least_10_changes_touching_the_component(int touching, boolean available) {
        final ProxyResult fixShare = proxy(shopOfComponentsWithChanges(touching).validate(), "degree", "fix share");

        assertEquals(available, fixShare.unavailableReason() == null);
        assertEquals(available, fixShare.partialRho() != null);
    }

    /** 100 changes over eight components, component i with i fixes; this many of the 100 subjects are conventional. */
    private static ValidationShop shopWithConventionalSubjects(int conventional) {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        int stillConventional = conventional - 36;
        for (int index = 1; index <= 8; index++) {
            final int touching = index <= 4 ? 12 : 13;
            for (int number = 0; number < touching; number++) {
                final boolean conventionalChange = number >= index && stillConventional-- > 0;
                shop.change(number < index ? "fix: bug" : conventionalChange ? "feat: add" : "wip", name(index), 10);
            }
            components.add(degreeRisingWithTheNumber(index));
        }
        return shop.sampleAtLastChange(components);
    }

    @ParameterizedTest(name = "{0} of 100 subjects follow Conventional Commits: the fix share is available: {1}")
    @CsvSource({"59,false", "60,true"})
    void the_fix_share_is_available_only_when_60_percent_of_all_subjects_follow_conventional_commits(
            int conventional, boolean available) {
        final ProxyResult fixShare = proxy(shopWithConventionalSubjects(conventional).validate(), "degree",
                "fix share");

        assertEquals(available, fixShare.unavailableReason() == null);
        assertEquals(available, fixShare.partialRho() != null);
    }

    private static final List<String> FIXES_BY_TYPE = List.of("fix: null check", "Bugfix(orders)!: totals",
            "hotfix: rollback");

    private static final List<String> NO_FIXES_BY_TYPE = List.of("feat: add fixtures", "fixture: add data");

    @Test
    void a_subject_is_a_fix_by_its_conventional_commits_type_and_not_by_the_letters_it_starts_with() {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= 8; index++) {
            final int fixes = index;
            shop.changes(10, name(index), 100, number -> number < fixes ? FIXES_BY_TYPE.get(number % 3)
                    : NO_FIXES_BY_TYPE.get(number % 2));
            components.add(degreeRisingWithTheNumber(index));
        }

        assertEquals(1.0, proxy(shop.sampleAtLastChange(components).validate(), "degree", "fix share").partialRho(),
                1e-9);
    }

    @Test
    void a_component_with_no_mix_row_of_at_least_10_classified_types_is_left_out_of_the_mix_measure() {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= 12; index++) {
            shop.changes(12, name(index), 120, number -> "feat: add");
            components.add(MeasuredComponents.component(ValidationShop.component(name(index)), 1000 + 100 * index,
                    0.0, MeasuredComponents.mix("db", "database", index == 12 ? 9 : 12, 0.05 * index)));
        }

        final ValidationResult result = shop.sampleAtLastChange(components).validate();

        assertEquals(11, measure(result, "mix").n());
        assertEquals(12, measure(result, "size").n());
    }

    /** Job x holds 12 classified types and shares that rise with the number, job y holds 9 and a share of 0.70. */
    private static ComponentMeasures crossingTwoJobs(int index) {
        final ComponentMeasures base = MeasuredComponents.component(ValidationShop.component(name(index)),
                LINES[index - 1], 0.0, MeasuredComponents.mix("db", "x", 12, 0.5),
                MeasuredComponents.mix("db", "y", 9, 0.5));
        return new ComponentMeasures(base.name(), base.module(), base.group(), base.size(), base.paradigmMix(),
                base.suppressions(), base.degree(), base.reach(),
                base.unresolvedReferences(),
                List.of(new CrossFamily("x", 0.05 * index, 0.0), new CrossFamily("y", 0.70, 0.0)));
    }

    @Test
    void cross_family_reach_is_the_highest_share_over_the_jobs_with_at_least_10_classified_types() {
        final ValidationResult result = shopOfEight(ProxiesTest::crossingTwoJobs).validate();

        assertEquals(1.0, proxy(result, "cross-family reach", "churn/kLOC").partialRho(), 1e-9);
    }

    private static Migration migration(int patience, int index, MigrationState state) {
        return new Migration(patience, ValidationShop.component(name(index)), "database", "jdbc", state, null, null,
                List.of());
    }

    /**
     * Component i has i switches that are open or stalled at the sample, and as noise 9 - i that are a stable
     * plurality and, at patience 5, i * 5 % 8 that are stalled: the noise makes the count of all rows no ranking by i.
     */
    private static ValidationShop shopWithSwitches() {
        final ValidationShop shop = shopOfEight(ProxiesTest::degreeRisingWithTheNumber);
        for (int index = 1; index <= 8; index++) {
            for (int row = 0; row < index; row++) {
                shop.migration(migration(3, index, row % 3 == 0 ? MigrationState.OPEN : MigrationState.STALLED));
            }
            for (int row = 0; row < 9 - index; row++) {
                shop.migration(migration(3, index, MigrationState.STABLE_PLURALITY));
            }
            for (int row = 0; row < index * 5 % 8; row++) {
                shop.migration(migration(5, index, MigrationState.STALLED));
            }
        }
        return shop;
    }

    @Test
    void migrations_are_the_open_plus_the_stalled_switches_at_the_sample_at_patience_3() {
        final ValidationResult result = shopWithSwitches().validate();

        assertEquals(1.0, proxy(result, "migrations", "churn/kLOC").partialRho(), 1e-9);
    }

    /** A component of the lines of the arrays above whose reach rises with its number and whose p90 falls with it. */
    private static ComponentMeasures reachingMoreWithTheNumber(int index) {
        final ComponentMeasures base = degreeRisingWithTheNumber(index);
        return new ComponentMeasures(base.name(), base.module(), base.group(), base.size(), base.paradigmMix(),
                base.suppressions(), base.degree(), new Reach(9 - index, 0.1 * index),
                base.unresolvedReferences(), base.crossFamilyReach());
    }

    @Test
    void reach_is_the_p90_normalized_of_the_component() {
        final ValidationResult result = shopOfEight(ProxiesTest::reachingMoreWithTheNumber).validate();

        assertEquals(1.0, proxy(result, "reach", "churn/kLOC").partialRho(), 1e-9);
    }

    /** A component whose suppressions per 1000 lines rise with its number while their count falls with it. */
    private static ComponentMeasures suppressingMoreWithTheNumber(int index) {
        final ComponentMeasures base = degreeRisingWithTheNumber(index);
        return new ComponentMeasures(base.name(), base.module(), base.group(), base.size(), base.paradigmMix(),
                new Suppressions(0.5 * index, Map.of("nullness", 9 - index)), base.degree(), base.reach(),
                base.unresolvedReferences(), base.crossFamilyReach());
    }

    @Test
    void suppressions_are_the_figure_per_1000_lines_of_the_component() {
        final ValidationResult result = shopOfEight(ProxiesTest::suppressingMoreWithTheNumber).validate();

        assertEquals(1.0, proxy(result, "suppressions", "churn/kLOC").partialRho(), 1e-9);
    }

    /** Each change of component i also touches i - 1 other components, so that it touches i in all. */
    private static ValidationShop shopOfChangesThatTouchMoreWithTheNumber() {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= LINES.length; index++) {
            final String[] others = IntStream.range(1, index).mapToObj(other -> "other" + other)
                    .toArray(String[]::new);
            shop.changes(TOUCHING[index - 1], name(index), CHURN[index - 1], number -> "feat: add", others);
            components.add(degreeRisingWithTheNumber(index));
        }
        return shop.sampleAtLastChange(components);
    }

    @Test
    void change_spread_is_the_mean_number_of_components_the_changes_touching_the_component_touched() {
        final ValidationResult result = shopOfChangesThatTouchMoreWithTheNumber().validate();

        assertEquals(1.0, proxy(result, "change spread", "churn/kLOC").partialRho(), 1e-9);
    }

    @Test
    void a_component_no_change_touched_has_no_churn_and_is_left_out_of_that_proxy_instead_of_giving_no_number() {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= 9; index++) {
            if (index < 9) {
                shop.changes(TOUCHING[index - 1], name(index), CHURN[index - 1], number -> "feat: add");
            }
            components.add(MeasuredComponents.sized(ValidationShop.component(name(index)),
                    index < 9 ? LINES[index - 1] : 900, index < 9 ? index : 0));
        }
        shop.change("feat: add", "elsewhere", 5);

        final ProxyResult churn = proxy(shop.sampleAtLastChange(components).validate(), "degree", "churn/kLOC");

        assertEquals(1.0, churn.partialRho(), 1e-9);
    }
}
