package tech.konnek.coherence.modules.change.internal;

import tech.konnek.coherence.modules.change.*;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;
import tech.konnek.coherence.utils.Stats;

import java.util.*;
import java.util.stream.*;

public final class DefaultChangeSpread implements ChangeSpread {

    private static final int MEDIAN = 50;

    private static final int P90 = 90;

    private final GitRepository git;

    public DefaultChangeSpread(GitRepository git) {
        this.git = git;
    }

    @Override
    public List<ChangeTouch> touches(List<ChangeUnit> units, Profile profile) {
        final TreeListingCache listing = new TreeListingCache(git, profile);
        final List<ChangeTouch> touches = new ArrayList<>();
        for (final ChangeUnit unit : units) {
            touches.add(touch(unit, listing.at(unit), profile.outlierComponents()));
        }
        return touches;
    }

    @Override
    public List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, int window) {
        final List<ChangeTouch> touches = touches(units, profile);
        final int last = units.stream().mapToInt(ChangeUnit::ordinal).max().orElse(0);
        final Map<Integer, List<ChangeTouch>> countedByWindow = touches.stream().filter(ChangeTouch::inScope)
                .collect(Collectors.groupingBy(touch -> (touch.ordinal() - 1) / window));
        return IntStream.iterate(1, from -> from <= last, from -> from + window).mapToObj(from -> {
            final int to = Math.min(from + window - 1, last);
            return window(from, to, null, to - from + 1 < window,
                    countedByWindow.getOrDefault((from - 1) / window, List.of()));
        }).toList();
    }

    @Override
    public List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, Period period) {
        final Map<Integer, ChangeTouch> countedByOrdinal = touches(units, profile).stream()
                .filter(ChangeTouch::inScope).collect(Collectors.toMap(ChangeTouch::ordinal, touch -> touch));
        final List<Map.Entry<String, List<ChangeUnit>>> groups = List.copyOf(period.groups(units).entrySet());
        return IntStream.range(0, groups.size()).mapToObj(index -> {
            final List<ChangeUnit> group = groups.get(index).getValue();
            return window(group.stream().mapToInt(ChangeUnit::ordinal).min().orElseThrow(),
                    group.stream().mapToInt(ChangeUnit::ordinal).max().orElseThrow(), groups.get(index).getKey(),
                    index == groups.size() - 1, group.stream().map(unit -> countedByOrdinal.get(unit.ordinal()))
                            .filter(Objects::nonNull).toList());
        }).toList();
    }

    private static SpreadWindow window(int from, int to, String period, boolean partial, List<ChangeTouch> counted) {
        final List<Integer> spreads = counted.stream().map(touch -> touch.components().size()).toList();
        return new SpreadWindow(from, to, period, percentile(spreads, MEDIAN), percentile(spreads, P90),
                counted.stream().mapToInt(ChangeTouch::churn).sum(), partial,
                (int) counted.stream().filter(ChangeTouch::outlier).count());
    }

    private static Integer percentile(List<Integer> spreads, int percent) {
        final Double value = Stats.percentile(spreads, percent);
        return value == null ? null : value.intValue();
    }

    private static ChangeTouch touch(ChangeUnit unit, PathLocator locator, int outlierLimit) {
        final List<FileChange> inScope = unit.files().stream()
                .filter(file -> !components(file, locator).isEmpty()).toList();
        final Map<String, Integer> churnByComponent = new HashMap<>();
        inScope.forEach(file -> components(file, locator)
                .forEach(component -> churnByComponent.merge(component, file.added() + file.deleted(), Integer::sum)));
        return new ChangeTouch(unit.ordinal(), churnByComponent, inScope.stream()
                .mapToInt(file -> file.added() + file.deleted()).sum(), !inScope.isEmpty(),
                churnByComponent.size() > outlierLimit);
    }

    private static Set<String> components(FileChange file, PathLocator locator) {
        return Stream.of(file.path(), file.oldPath()).filter(Objects::nonNull).map(locator::locate)
                .flatMap(Optional::stream).map(Location::component).collect(Collectors.toSet());
    }
}
