package tech.konnek.coherence.modules.snapshot.internal;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.snapshot.*;
import tech.konnek.coherence.utils.Progress;

import com.github.javaparser.*;
import com.github.javaparser.ast.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.type.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.*;

/** Parses with JavaParser; what a blob parses to is kept by its sha, so an unchanged blob is parsed once. */
public final class JavaParserSnapshots implements Snapshots {

    private static final Set<String> SUPPRESS_WARNINGS_NAMES = Set.of(SuppressionMarkers.SUPPRESS_WARNINGS,
            "java.lang." + SuppressionMarkers.SUPPRESS_WARNINGS);

    private final JavaParser parser = new JavaParser(
            new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_26));

    private final Map<String, Parsed> parsedByBlob = new ConcurrentHashMap<>();

    @Override
    public Snapshot take(SourceTree tree, Profile profile, Progress progress) {
        final List<ParsedFile> files = new ArrayList<>();
        final List<SkippedFile> skipped = new ArrayList<>();
        final ModuleLocator modules = new ModuleLocator(tree.pomPaths());
        final ComponentLocator locator = new ComponentLocator(profile.components(), profile.roles());
        final ScanFilter scope = new ScanFilter(profile.scan(), modules);
        final Map<Boolean, List<SourceFile>> byScope = tree.javaFiles(profile.scan().sourceRoots()).stream()
                .collect(Collectors.partitioningBy(file -> scope.admits(file.path())));
        progress.started("parse");
        for (final SourceFile file : byScope.get(true)) {
            final Optional<String> module = modules.of(file.path());
            if (module.isEmpty()) {
                skipped.add(new SkippedFile(file.path(), "no module"));
                continue;
            }
            final Parsed parsed = parsedOf(file);
            if (parsed.skippedBecause() == null) {
                files.add(new ParsedFile(file.path(), locator.locate(module.get(), parsed.packageName()),
                        parsed.lines(), parsed.types()));
            } else {
                skipped.add(new SkippedFile(file.path(), parsed.skippedBecause()));
            }
        }
        return new Snapshot(files, skipped,
                byScope.get(false).stream().flatMap(file -> parsedOf(file).types().stream()).toList());
    }

    private Parsed parsedOf(SourceFile file) {
        return parsedByBlob.computeIfAbsent(file.blobSha(), blob -> parse(file));
    }

    private Parsed parse(SourceFile file) {
        final String text = new String(file.content(), StandardCharsets.UTF_8);
        if (text.isEmpty()) {
            return Parsed.skipped("empty file");
        }
        final ParseResult<CompilationUnit> result = parser.parse(text);
        if (!result.isSuccessful()) {
            return Parsed.skipped("syntax error" + where(result.getProblems().get(0)));
        }
        final CompilationUnit unit = result.getResult().orElseThrow();
        final String packageName = unit.getPackageDeclaration().map(PackageDeclaration::getNameAsString)
                .orElse("");
        final List<String> imports = unit.getImports().stream()
                .map(imported -> imported.getNameAsString() + (imported.isAsterisk() ? ".*" : "")).toList();
        final Set<String> staticOwners = unit.getImports().stream().filter(ImportDeclaration::isStatic)
                .map(imported -> imported.isAsterisk() ? imported.getNameAsString()
                        : imported.getName().getQualifier().map(Name::asString).orElse(""))
                .collect(Collectors.toSet());
        final List<String> comments = unit.getAllComments().stream().map(Comment::getContent).toList();
        final List<TypeDeclaration<?>> declared = unit.getTypes();
        return new Parsed(packageName, (int) text.lines().count(),
                IntStream.range(0, declared.size())
                        .mapToObj(index -> new ParsedType(packageName + "." + declared.get(index).getNameAsString(),
                                isInterface(declared.get(index)), linesOf(declared.get(index)), imports,
                                annotationsIn(declared.get(index)), callsIn(declared.get(index)),
                                referencedNamesIn(declared.get(index)), supertypesIn(declared.get(index)),
                                memberTypesIn(declared.get(index)), staticOwners,
                                warningsSuppressedIn(declared.get(index)),
                                index == 0 ? comments : List.of()))
                        .toList(),
                null);
    }

    private static int linesOf(TypeDeclaration<?> type) {
        final Range range = type.getRange().orElseThrow();
        return range.end.line - range.begin.line + 1;
    }

    private static boolean isInterface(TypeDeclaration<?> type) {
        return type instanceof AnnotationDeclaration
                || type instanceof ClassOrInterfaceDeclaration declaration && declaration.isInterface();
    }

    private static int warningsSuppressedIn(TypeDeclaration<?> type) {
        return type.findAll(AnnotationExpr.class).stream()
                .filter(annotation -> SUPPRESS_WARNINGS_NAMES.contains(annotation.getNameAsString()))
                .mapToInt(JavaParserSnapshots::valuesOf).sum();
    }

    private static int valuesOf(AnnotationExpr annotation) {
        return switch (annotation) {
            case SingleMemberAnnotationExpr single -> count(single.getMemberValue());
            case NormalAnnotationExpr normal -> normal.getPairs().stream()
                    .filter(pair -> "value".equals(pair.getNameAsString())).mapToInt(pair -> count(pair.getValue()))
                    .sum();
            default -> 0;
        };
    }

    private static int count(Expression value) {
        return value instanceof ArrayInitializerExpr array ? array.getValues().size() : 1;
    }

    /** The names of types and annotations as written, left out when the first segment is declared in the type. */
    private static Set<String> referencedNamesIn(TypeDeclaration<?> type) {
        final Set<String> declared = Stream.concat(
                type.findAll(TypeDeclaration.class).stream().map(TypeDeclaration::getNameAsString),
                type.findAll(TypeParameter.class).stream().map(TypeParameter::getNameAsString))
                .collect(Collectors.toSet());
        final Stream<String> types = type.findAll(ClassOrInterfaceType.class).stream()
                .filter(named -> named.getParentNode().filter(ClassOrInterfaceType.class::isInstance)
                        .map(ClassOrInterfaceType.class::cast).flatMap(ClassOrInterfaceType::getScope)
                        .filter(scope -> scope == named).isEmpty())
                .filter(named -> !isVariableBeforeMethodReference(named))
                .map(ClassOrInterfaceType::getNameWithScope);
        final Stream<String> annotations = type.findAll(AnnotationExpr.class).stream()
                .map(AnnotationExpr::getNameAsString);
        return Stream.concat(types, annotations)
                .filter(name -> declared.stream().noneMatch(own -> name.equals(own) || name.startsWith(own + ".")))
                .collect(Collectors.toSet());
    }

    private static Set<String> supertypesIn(TypeDeclaration<?> type) {
        return type.findAll(TypeDeclaration.class).stream().flatMap(JavaParserSnapshots::supertypesOf)
                .map(ClassOrInterfaceType::getNameWithScope).collect(Collectors.toSet());
    }

    private static Stream<ClassOrInterfaceType> supertypesOf(TypeDeclaration<?> declared) {
        return switch (declared) {
            case ClassOrInterfaceDeclaration declaration -> Stream.concat(declaration.getExtendedTypes().stream(),
                    declaration.getImplementedTypes().stream());
            case EnumDeclaration declaration -> declaration.getImplementedTypes().stream();
            case RecordDeclaration declaration -> declaration.getImplementedTypes().stream();
            default -> Stream.empty();
        };
    }

    private static Set<String> memberTypesIn(TypeDeclaration<?> type) {
        return type.getMembers().stream().filter(BodyDeclaration::isTypeDeclaration)
                .map(member -> member.asTypeDeclaration().getNameAsString()).collect(Collectors.toSet());
    }

    /** JavaParser reads {@code secrets::masked} as a type named secrets; a lowercase name there is a variable. */
    private static boolean isVariableBeforeMethodReference(ClassOrInterfaceType named) {
        return Character.isLowerCase(named.getNameAsString().charAt(0))
                && named.getParentNode().filter(TypeExpr.class::isInstance).flatMap(Node::getParentNode)
                        .filter(MethodReferenceExpr.class::isInstance).isPresent();
    }

    private static Set<String> annotationsIn(TypeDeclaration<?> type) {
        final Set<String> names = new TreeSet<>();
        type.findAll(AnnotationExpr.class).forEach(annotation -> names.add(annotation.getNameAsString()));
        return names;
    }

    /** Calls on a named receiver; a variable counts as the simple name of the type it is declared with. */
    private static Set<String> callsIn(TypeDeclaration<?> type) {
        final Map<String, String> declaredTypes = new HashMap<>();
        type.findAll(VariableDeclarator.class)
                .forEach(variable -> declaredTypes.put(variable.getNameAsString(), simpleName(variable.getType())));
        type.findAll(Parameter.class)
                .forEach(parameter -> declaredTypes.put(parameter.getNameAsString(), simpleName(parameter.getType())));
        final Set<String> calls = new TreeSet<>();
        for (final MethodCallExpr call : type.findAll(MethodCallExpr.class)) {
            call.getScope().filter(scope -> scope.isNameExpr() || scope.isFieldAccessExpr()).ifPresent(scope -> {
                calls.add(scope + "." + call.getNameAsString());
                if (scope.isNameExpr() && declaredTypes.containsKey(scope.toString())) {
                    calls.add(declaredTypes.get(scope.toString()) + "." + call.getNameAsString());
                }
            });
        }
        return calls;
    }

    private static String simpleName(Type type) {
        return type.isClassOrInterfaceType() ? type.asClassOrInterfaceType().getNameAsString() : type.asString();
    }

    private static String where(Problem problem) {
        return problem.getLocation().flatMap(TokenRange::toRange).map(range -> " at line " + range.begin.line)
                .orElse("");
    }

    /** What one blob parses to, or why it cannot be measured; it does not depend on where the blob sits. */
    private record Parsed(String packageName, int lines, List<ParsedType> types, String skippedBecause) {

        static Parsed skipped(String reason) {
            return new Parsed("", 0, List.of(), reason);
        }
    }
}
