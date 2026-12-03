package com.imzako.wuwa;

import java.io.IOException;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DotEnvLoader {

    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Za-z_][A-Za-z0-9_]*)}");
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private DotEnvLoader() {
    }

    static void loadFor(Class<?> applicationClass) {
        for (Path candidate : candidates(applicationClass)) {
            if (!Files.isRegularFile(candidate)) {
                continue;
            }
            try {
                Map<String, String> values = read(candidate, System.getenv());
                applySpringProperties(values, System.getenv());
                System.out.println("Loaded application environment from " + candidate);
                return;
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to load " + candidate, exception);
            }
        }
    }

    static Map<String, String> read(Path path, Map<String, String> processEnvironment) throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        int lineNumber = 0;
        for (String sourceLine : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            lineNumber++;
            String line = sourceLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                throw new IOException("Invalid .env entry at line " + lineNumber);
            }

            String name = line.substring(0, separator).trim();
            if (!NAME.matcher(name).matches()) {
                throw new IOException("Invalid .env name at line " + lineNumber);
            }
            String value = unquote(line.substring(separator + 1).trim());
            values.put(name, expand(value, values, processEnvironment));
        }
        return values;
    }

    private static void applySpringProperties(
            Map<String, String> values,
            Map<String, String> processEnvironment) {
        values.forEach((name, value) -> {
            if (!name.startsWith("SPRING_") || processEnvironment.containsKey(name)) {
                return;
            }
            String propertyName = name.toLowerCase(java.util.Locale.ROOT).replace('_', '.');
            if (System.getProperty(propertyName) == null) {
                System.setProperty(propertyName, value);
            }
        });
    }

    private static List<Path> candidates(Class<?> applicationClass) {
        List<Path> candidates = new ArrayList<>();
        try {
            URI uri = applicationClass.getProtectionDomain().getCodeSource().getLocation().toURI();
            if ("file".equalsIgnoreCase(uri.getScheme())) {
                addLocationCandidate(candidates, Path.of(uri));
            }
        } catch (URISyntaxException | IllegalArgumentException | SecurityException exception) {
            // Classpath and working-directory fallbacks below remain available.
        }

        String classPath = System.getProperty("java.class.path", "");
        for (String entry : classPath.split(Pattern.quote(File.pathSeparator))) {
            if (!entry.isBlank()) {
                addLocationCandidate(candidates, Path.of(entry));
            }
        }

        Path workingDirectory = Path.of("").toAbsolutePath().normalize().resolve(".env");
        if (!candidates.contains(workingDirectory)) {
            candidates.add(workingDirectory);
        }
        return candidates;
    }

    private static void addLocationCandidate(List<Path> candidates, Path source) {
        Path location = source.toAbsolutePath().normalize();
        Path directory = Files.isDirectory(location) ? location : location.getParent();
        if (directory != null) {
            Path candidate = directory.resolve(".env");
            if (!candidates.contains(candidate)) {
                candidates.add(candidate);
            }
        }
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '\'' && last == '\'') || (first == '"' && last == '"')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

    private static String expand(
            String value,
            Map<String, String> loadedValues,
            Map<String, String> processEnvironment) {
        Matcher matcher = VARIABLE.matcher(value);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String replacement = loadedValues.getOrDefault(
                    matcher.group(1),
                    processEnvironment.getOrDefault(matcher.group(1), ""));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
