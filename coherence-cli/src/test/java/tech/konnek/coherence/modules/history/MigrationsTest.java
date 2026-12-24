package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.measure.MeasureFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MigrationsTest {

    private static final String ORDERS = "com.acme.shop.modules.orders";

    private static final double[] SERIES = {60, 45, 30, 29, 31, 30};

    private static ShopHistory jdbcShares(double... percent) {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(percent.length);
        for (int index = 0; index < percent.length; index++) {
            shop.at(index + 1, percent[index]);
        }
        return shop;
    }

    private static HistoryResult sampled(ShopHistory shop) {
        final InMemoryGitRepository git = shop.repository();
        return HistoryFactory.history(MeasureFactory.coherence())
                .sample(git, git.resolve("HEAD"), shop.profile(),
                        new HistoryOptions(new Sampling.EveryChanges(1, 100), false));
    }

    private static Optional<Migration> jdbcInOrders(HistoryResult result, int patience) {
        return result.migrations().stream().filter(migration -> migration.patience() == patience
                && migration.component().equals(ORDERS) && migration.family().equals("jdbc")).findFirst();
    }

    @ParameterizedTest(name = "after {0} samples of jdbc 60, 45, 30, 29, 31, 30 the way is {1}")
    @CsvSource({"2,OPEN", "3,OPEN", "4,OPEN", "5,OPEN", "6,STALLED"})
    void a_way_is_open_while_it_moved_5_points_within_the_last_3_samples_and_stalled_once_it_stays_quiet(
            int samples, MigrationState expected) {
        final HistoryResult result = sampled(jdbcShares(Arrays.copyOf(SERIES, samples)));

        assertEquals(expected, jdbcInOrders(result, 3).orElseThrow().state());
    }

    @Test
    void a_stalled_way_names_the_first_quiet_sample_and_its_shares_in_percent() {
        final Migration stalled = jdbcInOrders(sampled(jdbcShares(SERIES)), 3).orElseThrow();

        assertEquals(new Migration(3, ORDERS, "database", "jdbc", MigrationState.STALLED, 4,
                InMemoryGitRepository.commit(4), List.of(60.0, 45.0, 30.0, 29.0, 31.0, 30.0)), stalled);
    }

    /** The state of jdbc in orders at patience 3, or null when it has none. */
    private static MigrationState jdbcState(double... percent) {
        return jdbcInOrders(sampled(jdbcShares(percent)), 3).map(Migration::state).orElse(null);
    }

    @Test
    void a_way_that_keeps_moving_is_open() {
        assertEquals(MigrationState.OPEN, jdbcState(40, 50, 60));
    }

    @Test
    void a_way_that_stays_in_the_band_without_ever_moving_is_a_stable_plurality() {
        final Migration plurality = jdbcInOrders(sampled(jdbcShares(40, 38, 41, 40)), 3).orElseThrow();

        assertEquals(MigrationState.STABLE_PLURALITY, plurality.state());
        assertNull(plurality.sinceOrdinal());
        assertNull(plurality.sinceCommit());
    }

    @Test
    void a_way_that_fell_out_of_the_band_is_neither_open_nor_stalled_at_the_end() {
        assertNull(jdbcState(40, 20, 5));
    }

    @ParameterizedTest(name = "{0}, {1}, then {2} four times is {3}")
    @CsvSource({"30,20,10,", "30,20,10.1,STALLED", "70,80,90,", "70,80,89.9,STALLED"})
    void a_way_is_stalled_only_strictly_inside_the_band_of_10_to_90_percent(double first, double second,
                                                                          double end, MigrationState expected) {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(6, 1000);
        final double[] series = {first, second, end, end, end, end};
        for (int index = 0; index < series.length; index++) {
            shop.at(index + 1, series[index]);
        }

        assertEquals(expected, jdbcInOrders(sampled(shop), 3).map(Migration::state).orElse(null));
    }

    @Test
    void two_samples_are_too_few_for_a_stalled_way_at_patience_3() {
        assertNotEquals(MigrationState.STALLED, jdbcState(60, 40));
    }

    @Test
    void three_ways_of_one_job_are_judged_each_on_its_own_two_stalled_and_one_pinned_at_10_percent() {
        final Map<String, String> ways = new LinkedHashMap<>();
        ways.put("jackson", "com.fasterxml.jackson.Jackson");
        ways.put("jsonp", "jakarta.json.Json");
        ways.put("generated", "com.acme.generated.Generated");
        final double[] jackson = {40, 50, 60, 60, 60, 60};
        final double[] jsonp = {50, 40, 30, 30, 30, 30};
        final ShopHistory shop = ShopHistory.ofWays(6, ways);
        for (int index = 0; index < jackson.length; index++) {
            shop.at(index + 1, jackson[index], jsonp[index], 10);
        }

        final HistoryResult result = sampled(shop);

        final Map<String, Migration> byWay = new TreeMap<>();
        result.migrations().stream().filter(migration -> migration.patience() == 3)
                .forEach(migration -> byWay.put(migration.family(), migration));
        assertEquals(Set.of("jackson", "jsonp"), byWay.keySet());
        assertEquals(MigrationState.STALLED, byWay.get("jackson").state());
        assertEquals(4, byWay.get("jackson").sinceOrdinal());
        assertEquals(MigrationState.STALLED, byWay.get("jsonp").state());
        assertEquals(4, byWay.get("jsonp").sinceOrdinal());
    }

    @Test
    void an_empty_sample_is_bridged_when_the_quiet_stretch_of_a_way_is_counted() {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(7).at(1, 60).at(2, 45).at(3, 30).at(5, 29).at(6, 31)
                .at(7, 30);

        final Migration stalled = jdbcInOrders(sampled(shop), 3).orElseThrow();

        assertEquals(MigrationState.STALLED, stalled.state());
        assertEquals(InMemoryGitRepository.commit(5), stalled.sinceCommit());
        assertEquals(List.of(60.0, 45.0, 30.0, 29.0, 31.0, 30.0), stalled.shares());
    }

    @Test
    void a_failed_sample_and_an_unreliable_sample_between_others_change_nothing() {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(8).at(1, 60).at(2, 45).at(3, 30).at(5, 29).at(6, 31)
                .unreliableAt(7, 80).at(8, 30);
        shop.repository().failing(4, "fatal: bad object");

        final Migration stalled = jdbcInOrders(sampled(shop), 3).orElseThrow();

        assertEquals(MigrationState.STALLED, stalled.state());
        assertEquals(InMemoryGitRepository.commit(5), stalled.sinceCommit());
        assertEquals(List.of(60.0, 45.0, 30.0, 29.0, 31.0, 30.0), stalled.shares());
    }

    @Test
    void the_first_sample_in_which_a_way_appears_is_its_birth() {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(3).at(1, 100).at(2, 100).at(3, 70);

        final HistoryResult result = sampled(shop);

        assertEquals(List.of(new Birth(ORDERS, "database", "jdbc", 1, InMemoryGitRepository.commit(1)),
                new Birth(ORDERS, "database", "jpa", 3, InMemoryGitRepository.commit(3))), result.births());
    }

    @Test
    void each_way_is_judged_at_patience_2_3_and_5_stalled_since_the_same_sample_while_the_quiet_stretch_lasts() {
        final HistoryResult result = sampled(jdbcShares(SERIES));

        assertEquals(List.of(2, 3, 5), result.migrations().stream()
                .filter(migration -> migration.family().equals("jdbc")).map(Migration::patience).toList());
        assertEquals(List.of(MigrationState.STALLED, MigrationState.STALLED, MigrationState.OPEN),
                List.of(2, 3, 5).stream().map(patience -> jdbcInOrders(result, patience).orElseThrow().state())
                        .toList());
        assertEquals(4, jdbcInOrders(result, 2).orElseThrow().sinceOrdinal());
        assertEquals(4, jdbcInOrders(result, 3).orElseThrow().sinceOrdinal());
        assertNull(jdbcInOrders(result, 5).orElseThrow().sinceOrdinal());
    }
}
