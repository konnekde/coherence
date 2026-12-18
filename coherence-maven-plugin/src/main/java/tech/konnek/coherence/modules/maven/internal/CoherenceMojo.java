package tech.konnek.coherence.modules.maven.internal;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.nio.file.Path;

/** What every goal that runs once at the reactor root is given alike: the session, the profile and the output. */
abstract class CoherenceMojo extends AbstractMojo {

    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    private MavenSession session;

    @Parameter(property = "coherence.profile", defaultValue = "${session.topLevelProject.basedir}/coherence.json")
    private File profile;

    @Parameter(property = "coherence.outputDirectory",
            defaultValue = "${session.topLevelProject.build.directory}/coherence")
    private File coherenceOutputDirectory;

    final MavenSession session() {
        return session;
    }

    final Path profilePath() {
        return profile.toPath();
    }

    final Path outputPath() {
        return coherenceOutputDirectory.toPath();
    }
}
