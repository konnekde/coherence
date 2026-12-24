package tech.konnek.coherence.modules.git;

import tech.konnek.coherence.FixtureRepo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GitRepositoryTest {

    private static final Instant PINNED = Instant.parse("2026-12-17T00:00:00Z");

    @TempDir
    Path dir;

    @Test
    void two_committed_types_are_read_with_their_content() {
        final FixtureRepo fixture = FixtureRepo.init(dir)
                .write("pom.xml", "<project/>")
                .write("lower/pom.xml", "<project/>")
                .write("src/main/java/a/A.java", "package a;\nclass A {}\n")
                .write("src/main/java/a/B.java", "package a;\nclass B {}\n")
                .commit("two types");
        final GitRepository git = fixture.repository();

        final Commit commit = git.resolve("HEAD");
        final SourceTree tree = git.sourceTree(commit);
        final List<SourceFile> files = tree.javaFiles(List.of("src/main/java"));

        assertEquals(List.of("lower/pom.xml", "pom.xml"), tree.pomPaths());

        assertEquals(fixture.head(), commit.sha());
        assertEquals(dir.getFileName().toString(), commit.repository());
        assertEquals(List.of("src/main/java/a/A.java", "src/main/java/a/B.java"),
                files.stream().map(SourceFile::path).toList());
        assertEquals("package a;\nclass B {}\n", new String(files.get(1).content(), StandardCharsets.UTF_8));
    }

    @Test
    void a_file_marked_export_ignore_is_still_read() {
        final GitRepository git = FixtureRepo.init(dir)
                .write(".gitattributes", "src/main/java/a/Ignored.java export-ignore\n")
                .write("src/main/java/a/Ignored.java", "package a;\nclass Ignored {}\n")
                .write("src/main/java/a/Kept.java", "package a;\nclass Kept {}\n")
                .commit("export-ignore").repository();

        final List<SourceFile> files = git.sourceTree(git.resolve("HEAD")).javaFiles(List.of("src/main/java"));

        assertEquals(List.of("src/main/java/a/Ignored.java", "src/main/java/a/Kept.java"),
                files.stream().map(SourceFile::path).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"HEAD~1", "v1", "SHORT"})
    void a_relative_revision_a_tag_or_a_short_sha_names_a_commit(String revision) {
        final FixtureRepo fixture = FixtureRepo.init(dir).write("a.txt", "one").commit("first").tag("v1");
        final String first = fixture.head();
        fixture.write("a.txt", "two").commit("second");

        final Commit commit = fixture.repository().resolve("SHORT".equals(revision) ? first.substring(0, 7) : revision);

        assertEquals(first, commit.sha());
    }

    @Test
    void a_revision_that_is_no_commit_is_refused_and_an_option_never_reaches_git() {
        final FixtureRepo fixture = FixtureRepo.init(dir).write("a.txt", "one").commit("first");
        final Path created = dir.resolveSibling(dir.getFileName() + "-x");
        final GitRepository git = fixture.repository();

        for (String revision : List.of("does-not-exist", "--output=" + created, "HEAD^{tree}")) {
            assertEquals(revision, assertThrows(UnknownRevisionException.class, () -> git.resolve(revision))
                    .revision());
        }
        assertFalse(Files.exists(created));
    }

    @Test
    void a_git_process_that_fails_throws_a_git_exception_with_its_command_and_error_output() throws IOException {
        final FixtureRepo fixture = FixtureRepo.init(dir).write("src/main/java/a/A.java", "package a;\nclass A {}\n")
                .commit("one");
        final GitRepository git = fixture.repository();
        final Commit commit = git.resolve("HEAD");
        final String tree = fixture.git("rev-parse", "HEAD^{tree}");
        final Path object = dir.resolve(".git/objects").resolve(tree.substring(0, 2)).resolve(tree.substring(2));
        object.toFile().setWritable(true);
        Files.delete(object);

        final GitException failure = assertThrows(GitException.class, () -> git.sourceTree(commit).pomPaths());

        assertTrue(failure.command().contains("ls-tree"));
        assertFalse(failure.stderr().isBlank());
    }

    @Test
    void a_git_failure_in_the_middle_of_the_log_throws_a_git_exception_with_the_command_and_the_error_output()
            throws IOException {
        final FixtureRepo fixture = FixtureRepo.init(dir).write("a.txt", "one\n").commit("first")
                .write("a.txt", "two\n").commit("second").write("a.txt", "three\n").commit("third");
        final GitRepository git = fixture.repository();
        final Commit head = git.resolve("HEAD");
        final String tree = fixture.git("rev-parse", "HEAD~1^{tree}");
        final Path object = dir.resolve(".git/objects").resolve(tree.substring(0, 2)).resolve(tree.substring(2));
        object.toFile().setWritable(true);
        Files.delete(object);

        final GitException failure = assertThrows(GitException.class, () -> git.changeUnits(head));

        assertTrue(failure.command().contains("log"));
        assertFalse(failure.stderr().isBlank());
    }

    @Test
    void a_shallow_clone_is_shallow_and_a_full_repository_is_not() throws IOException {
        final FixtureRepo origin = FixtureRepo.init(Files.createDirectory(dir.resolve("origin")))
                .write("a.txt", "one\n").commit("first")
                .write("a.txt", "two\n").commit("second").write("a.txt", "three\n").commit("third");
        final FixtureRepo clone = origin.shallowClone(dir.resolve("clone"), 2);

        assertFalse(origin.repository().isShallow());
        assertTrue(clone.repository().isShallow());
    }

    @Test
    void the_change_units_of_three_commits_and_a_merge_are_numbered_from_the_oldest_with_their_line_counts() {
        final FixtureRepo fixture = FixtureRepo.init(dir)
                .write("a.txt", "one\n").commit("A");
        final String shaA = fixture.head();
        fixture.write("a.txt", "one\ntwo\nthree\n").write("b.txt", "bee\n").write("bin.dat", "\0\1\2").commit("B");
        final String shaB = fixture.head();
        fixture.branch("side").write("c.txt", "see\n").commit("side one").write("d.txt", "dee\ndee\n")
                .commit("side two");
        fixture.checkout("main").git("mv", "a.txt", "aa.txt");
        fixture.commit("C");
        final String shaC = fixture.head();
        fixture.merge("side", "merge side");
        final String shaMerge = fixture.head();
        final GitRepository git = fixture.repository();
        final String repository = dir.getFileName().toString();

        final List<ChangeUnit> units = git.changeUnits(git.resolve("HEAD"));

        assertEquals(List.of(
                new ChangeUnit(1, new Commit(repository, shaA), PINNED, "A",
                        List.of(new FileChange("a.txt", null, 1, 0, false))),
                new ChangeUnit(2, new Commit(repository, shaB), PINNED, "B",
                        List.of(new FileChange("a.txt", null, 2, 0, false), new FileChange("b.txt", null, 1, 0, false),
                                new FileChange("bin.dat", null, 0, 0, true))),
                new ChangeUnit(3, new Commit(repository, shaC), PINNED, "C",
                        List.of(new FileChange("aa.txt", "a.txt", 0, 0, false))),
                new ChangeUnit(4, new Commit(repository, shaMerge), PINNED, "merge side",
                        List.of(new FileChange("c.txt", null, 1, 0, false),
                                new FileChange("d.txt", null, 2, 0, false)))),
                units);
    }

    @ParameterizedTest(name = "a change committed at {0} carries that date")
    @ValueSource(strings = {"2026-03-09T10:00:00Z", "2040-01-01T00:00:00Z"})
    void a_change_unit_carries_the_committer_date_not_the_author_date(String committed) {
        final GitRepository git = FixtureRepo.init(dir).write("a.txt", "one\n")
                .commit("committed later than it was authored", Instant.parse(committed)).repository();

        final List<ChangeUnit> units = git.changeUnits(git.resolve("HEAD"));

        assertEquals(List.of(Instant.parse(committed)), units.stream().map(ChangeUnit::committed).toList());
    }

    @Test
    void only_the_committed_head_is_read_and_the_repository_is_left_as_it_was() {
        final FixtureRepo fixture = FixtureRepo.init(dir)
                .write(".gitignore", "build/\n")
                .write("src/main/java/a/A.java", "package a;\nclass A {}\n")
                .write("src/main/java/a/B.java", "package a;\nclass B {}\n")
                .write("src/main/java/a/C.java", "package a;\nclass C {}\n")
                .commit("three types")
                .write("src/main/java/a/Staged.java", "package a;\nclass Staged {}\n");
        fixture.git("add", "src/main/java/a/Staged.java");
        fixture.write("src/main/java/a/Untracked.java", "package a;\nclass Untracked {}\n")
                .write("build/generated/G.java", "package g;\nclass G {}\n");
        final String statusBefore = fixture.git("status", "--porcelain", "--ignored");
        final String headBefore = fixture.head();
        final GitRepository git = fixture.repository();

        final List<SourceFile> files = git.sourceTree(git.resolve("HEAD")).javaFiles(List.of("src/main/java"));

        assertEquals(3, files.size());
        assertEquals(statusBefore, fixture.git("status", "--porcelain", "--ignored"));
        assertEquals(headBefore, fixture.head());
    }
}
