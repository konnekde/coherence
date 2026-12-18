package tech.konnek.coherence.modules.snapshot;

import java.util.*;

/**
 * One top-level type: {@code name} is qualified by its package; {@code imports} are those of its file;
 * {@code annotations} are the names, as written, of every annotation in the type and its members; {@code calls}
 * are the calls on a named receiver, as {@code Receiver.method}, once with the receiver as written and once with
 * the type the receiver was declared with. {@code referencedNames} are the type names, simple or qualified as
 * written, that its fields, parameters, return types, locals, casts, object creations, supertypes and annotations
 * use, without the type itself, its nested types and its type parameters. {@code supertypes} are the names, as
 * written, in the extends and implements clauses of the type and of its nested types; {@code memberTypes} are the
 * simple names of the types declared directly in its body. {@code staticImportOwners} are the
 * types, as written, whose members its file imports statically. {@code warningsSuppressed} counts the values of
 * every SuppressWarnings annotation in the type and its members. {@code comments} are the texts of every comment
 * in the file, held by its first type, so that no comment is counted twice. {@code isInterface} is true for an
 * interface and an annotation type; an enum or a record is a class. {@code lines} are the lines of its declaration,
 * comments inside included.
 */
public record ParsedType(String name, boolean isInterface, int lines, List<String> imports, Set<String> annotations,
                         Set<String> calls, Set<String> referencedNames, Set<String> supertypes,
                         Set<String> memberTypes, Set<String> staticImportOwners, int warningsSuppressed,
                         List<String> comments) {

    public ParsedType {
        imports = List.copyOf(imports);
        annotations = Set.copyOf(annotations);
        calls = Set.copyOf(calls);
        referencedNames = Set.copyOf(referencedNames);
        supertypes = Set.copyOf(supertypes);
        memberTypes = Set.copyOf(memberTypes);
        staticImportOwners = Set.copyOf(staticImportOwners);
        comments = List.copyOf(comments);
    }
}
