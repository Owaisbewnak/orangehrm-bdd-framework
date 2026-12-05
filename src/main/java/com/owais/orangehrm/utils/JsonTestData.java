package com.owais.orangehrm.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Reads JSON test data from src/test/resources/testdata. */
public final class JsonTestData {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RESOURCE = "testdata/employees.json";

    private JsonTestData() {
    }

    public static List<Map<String, String>> readEmployees() {
        // Classpath first (the normal Maven/Eclipse route). The
        // 2026-12-03 run failed with "testdata/employees.json not
        // found" even though the file exists in the project — Eclipse
        // had not copied the resource to the classpath output. Fall
        // back to the file on disk so a stale resources copy can
        // never fail the scenario again, and name every location
        // tried if all of them miss.
        InputStream in = JsonTestData.class.getClassLoader().getResourceAsStream(RESOURCE);
        String source = "classpath:" + RESOURCE;
        if (in == null) {
            Path[] candidates = {
                    Path.of("src/test/resources", RESOURCE),
                    Path.of("target/test-classes", RESOURCE)
            };
            for (Path candidate : candidates) {
                if (Files.isRegularFile(candidate)) {
                    try {
                        in = new FileInputStream(candidate.toFile());
                        source = candidate.toString();
                        break;
                    } catch (Exception e) {
                        throw new IllegalStateException(
                                "Found " + candidate + " but could not open it", e);
                    }
                }
            }
        }
        if (in == null) {
            throw new IllegalStateException("employees.json not found on the classpath ("
                    + RESOURCE + ") or at src/test/resources/" + RESOURCE
                    + " or target/test-classes/" + RESOURCE
                    + " — check the file exists and refresh the project (F5)");
        }
        try (InputStream stream = in) {
            return MAPPER.readValue(stream, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read employees.json from " + source, e);
        }
    }
}
