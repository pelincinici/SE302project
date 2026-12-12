package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nTest {

    private static final String FOLDER = "/edu/ieu/se302/examscheduler/i18n/";

    @AfterEach
    void backToEnglish() {
        I18n.use(I18n.ENGLISH);
    }

    @Test
    void bothLanguagesHaveTheSameKeys() throws Exception {
        assertEquals(load("messages.properties").stringPropertyNames(),
                load("messages_tr.properties").stringPropertyNames());
    }

    @Test
    void everyKeyUsedInTheCodeIsInBothFiles() throws Exception {
        Properties english = load("messages.properties");
        Properties turkish = load("messages_tr.properties");
        Set<String> missing = new TreeSet<>();
        for (String key : keysUsedInCode()) {
            if (!english.containsKey(key) || !turkish.containsKey(key)) {
                missing.add(key);
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void bothLanguagesUseTheSameValuesInEachText() throws Exception {
        Properties english = load("messages.properties");
        Properties turkish = load("messages_tr.properties");
        Pattern value = Pattern.compile("\\{\\d}");
        List<String> different = new ArrayList<>();
        for (String key : english.stringPropertyNames()) {
            Set<String> en = new TreeSet<>();
            Set<String> tr = new TreeSet<>();
            value.matcher(english.getProperty(key)).results().forEach(m -> en.add(m.group()));
            value.matcher(turkish.getProperty(key, "")).results().forEach(m -> tr.add(m.group()));
            if (!en.equals(tr)) {
                different.add(key + " " + en + " " + tr);
            }
        }
        assertEquals(List.of(), different);
    }

    @Test
    void datesAndTimesInEnglishAndTurkish() {
        LocalDate monday = LocalDate.of(2026, 11, 9);
        ExamPeriod period = new ExamPeriod(monday, 5, List.of(new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0))));

        I18n.use(I18n.ENGLISH);
        assertEquals("9 November 2026 (Monday)", I18n.date(monday));
        assertEquals("Monday, 9 November 2026", I18n.dayTitle(monday));
        assertEquals("9 November 2026 (Monday), 09:00–11:00", I18n.dateAndHours(period.getTimeSlot(0, 0)));
        assertEquals("09.11.2026 – 13.11.2026, 1 slots a day", I18n.period(period));

        I18n.use(I18n.TURKISH);
        assertEquals("9 Kasım 2026 (Pazartesi)", I18n.date(monday));
        assertEquals("Pazartesi, 9 Kasım 2026", I18n.dayTitle(monday));
        assertEquals("09.11.2026 – 13.11.2026, günde 1 slot", I18n.period(period));
    }

    @Test
    void textsWithValuesAndCounts() {
        I18n.use(I18n.ENGLISH);
        assertEquals("Files: Imported (10 classrooms, 20 courses, 250 students)",
                I18n.t("status.files.imported", 10, 20, 250));
        assertEquals("1 exam", I18n.count("count.exams", 1));
        assertEquals("4 exams", I18n.count("count.exams", 4));
        I18n.use(I18n.TURKISH);
        assertEquals("Dosyalar: Yüklendi (10 derslik, 20 ders, 250 öğrenci)",
                I18n.t("status.files.imported", 10, 20, 250));
        assertEquals("Dil", I18n.t("menu.language"));
    }

    @Test
    void englishIsUsedForAnyOtherLanguage() {
        I18n.use(Locale.GERMAN);
        assertEquals(I18n.ENGLISH, I18n.getLocale());
        assertEquals("File", I18n.t("menu.file"));
    }

    @Test
    void missingKeyShowsTheKey() {
        assertEquals("no.such.key", I18n.t("no.such.key"));
    }

    // ------------------------------------------------------------ helpers

    private static Properties load(String name) throws Exception {
        Properties properties = new Properties();
        try (InputStream in = I18nTest.class.getResourceAsStream(FOLDER + name)) {
            assertTrue(in != null, name + " is missing");
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }

    /** Keys written as I18n.t("key") or I18n.count("key") in src/main/java. */
    private static Set<String> keysUsedInCode() throws Exception {
        Pattern call = Pattern.compile("I18n\\.(t|count)\\(\"([a-zA-Z0-9.]+)\"");
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = call.matcher(Files.readString(file));
                while (m.find()) {
                    if (m.group(1).equals("count")) {
                        keys.add(m.group(2) + ".one");
                        keys.add(m.group(2) + ".many");
                    } else {
                        keys.add(m.group(2));
                    }
                }
            }
        }
        keys.remove("key");
        keys.remove("no.such.key");
        return keys;
    }
}
