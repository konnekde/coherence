package tech.konnek.coherence.modules.profile.internal;

import tech.konnek.coherence.modules.profile.*;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

public final class ProfileReader {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    private static final String REMOVE_THE_FIELD = "remove the field";

    private ProfileReader() {
    }

    public static Profile read(Path file) {
        final String shown = file.toString();
        try {
            final byte[] bytes = Files.readAllBytes(file);
            final ProfileDto dto = MAPPER.readValue(bytes, ProfileDto.class);
            ProfileRules.check(dto, shown);
            return dto.toProfile(Optional.ofNullable(file.getFileName()).map(Path::toString).orElse(shown),
                    "sha256:" + sha256(bytes));
        } catch (JsonParseException e) {
            throw new ProfileException(shown + " line " + e.getLocation().getLineNr() + " column "
                    + e.getLocation().getColumnNr() + ": malformed JSON", "fix the JSON at that place");
        } catch (UnrecognizedPropertyException e) {
            throw unknownField(shown, e);
        } catch (NoSuchFileException e) {
            throw new ProfileException("profile file " + shown + " not found", "pass --profile with an existing file");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ProfileException unknownField(String file, UnrecognizedPropertyException e) {
        final String field = e.getPropertyName();
        final List<JsonMappingException.Reference> path = e.getPath();
        if (path.size() == 1) {
            return new ProfileException("%s: unknown section \"%s\"".formatted(file, field),
                    "remove the section or use one the profile format knows");
        }
        if ("families".equals(path.get(0).getFieldName())) {
            return new ProfileException("%s: way \"%s\" has the unknown field \"%s\"".formatted(file,
                    path.get(2).getFieldName(), field), REMOVE_THE_FIELD);
        }
        return new ProfileException("%s: section \"%s\" has the unknown field \"%s\"".formatted(file,
                path.get(0).getFieldName(), field), REMOVE_THE_FIELD);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every JDK has SHA-256", e);
        }
    }
}
