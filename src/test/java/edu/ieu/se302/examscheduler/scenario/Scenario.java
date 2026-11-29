package edu.ieu.se302.examscheduler.scenario;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;

import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * One test scenario from src/test/resources/scenarios/NAME:
 * classrooms.csv, courses.csv, scenario.properties and, for solvable ones, solution.csv
 * (one valid schedule that shows the data can be solved).
 */
final class Scenario {

    /** One line of solution.csv: course;day;slot;room1+room2 (day and slot start from 0). */
    record SolutionRow(String course, int day, int slot, List<String> classrooms) {
    }

    final String name;
    final Properties properties = new Properties();
    final List<Classroom> classrooms;
    final List<Course> courses;
    final List<SolutionRow> solution = new ArrayList<>();

    private Scenario(String name) throws Exception {
        this.name = name;
        Path folder = root().resolve(name);
        try (Reader reader = Files.newBufferedReader(folder.resolve("scenario.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        classrooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        courses = new CourseStudentReader().read(folder.resolve("courses.csv"));

        Path solutionFile = folder.resolve("solution.csv");
        if (Files.exists(solutionFile)) {
            List<String> lines = Files.readAllLines(solutionFile, StandardCharsets.UTF_8);
            for (String line : lines.subList(1, lines.size())) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(";");
                solution.add(new SolutionRow(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                        Arrays.asList(parts[3].split("\\+"))));
            }
        }
    }

    static Scenario load(String name) throws Exception {
        return new Scenario(name);
    }

    static Path root() throws Exception {
        URL url = Scenario.class.getResource("/scenarios");
        if (url == null) {
            throw new IllegalStateException("src/test/resources/scenarios is missing");
        }
        return Path.of(url.toURI());
    }

    /** Names of all scenario folders, sorted. */
    static Stream<String> allNames() throws Exception {
        try (Stream<Path> folders = Files.list(root())) {
            return folders.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList().stream();
        }
    }

    static Stream<String> namesExpected(String expected) throws Exception {
        List<String> names = new ArrayList<>();
        for (String name : allNames().toList()) {
            if (load(name).expected().equals(expected)) {
                names.add(name);
            }
        }
        return names.stream();
    }

    String expected() {
        return properties.getProperty("expected");
    }

    int days() {
        return Integer.parseInt(properties.getProperty("days"));
    }

    int slotsPerDay() {
        return properties.getProperty("slotHours").split(",").length;
    }

    int number(String key) {
        return Integer.parseInt(properties.getProperty(key));
    }

    int totalSeats() {
        return classrooms.stream().mapToInt(Classroom::getCapacity).sum();
    }

    int biggestRoom() {
        return classrooms.stream().mapToInt(Classroom::getCapacity).max().orElse(0);
    }

    Course course(String code) {
        return courses.stream().filter(c -> c.getCode().equals(code)).findFirst()
                .orElseThrow(() -> new AssertionError(name + ": course not found: " + code));
    }
}
