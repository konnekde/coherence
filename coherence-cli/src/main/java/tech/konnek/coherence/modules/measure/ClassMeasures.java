package tech.konnek.coherence.modules.measure;

/**
 * What is measured of one counted type: {@code name} is qualified, {@code component} is the name of its component and
 * {@code lines} those of its declaration. {@code fanOut} is the project types it uses and {@code fanIn} the project
 * types that use it; {@code reachNormalized} the types it reaches within three steps over the types of its
 * component; {@code suppressionsPerKloc} its suppressions per 1000 lines. A figure that cannot be told is null.
 * {@code mixesWays} says it uses two or more ways of one job, unless the profile names the mix as intended;
 * {@code crossesWays} that it is classified for a job and reaches, within three steps, a type of another way of that
 * job.
 */
public record ClassMeasures(String name, String component, int lines, int fanOut, int fanIn, Double reachNormalized,
                            Double suppressionsPerKloc, boolean mixesWays, boolean crossesWays) {
}
