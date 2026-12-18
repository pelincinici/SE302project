package edu.ieu.se302.examscheduler.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelpContentTest {

    private final List<HelpContent.Topic> english = HelpContent.load(I18n.ENGLISH);
    private final List<HelpContent.Topic> turkish = HelpContent.load(I18n.TURKISH);

    @Test
    void bothLanguagesHaveTheSameNumberOfTopicsAndNoneIsEmpty() {
        assertEquals(11, english.size());
        assertEquals(english.size(), turkish.size());
        for (HelpContent.Topic topic : english) {
            assertFalse(topic.blocks().isEmpty(), topic.title());
        }
        for (HelpContent.Topic topic : turkish) {
            assertFalse(topic.blocks().isEmpty(), topic.title());
        }
    }

    @Test
    void topicsAreInTheOrderOfTheScreenSketch() {
        assertEquals(List.of("Getting Started", "Importing Files", "Exam Period Settings", "Manual Exam Entry",
                "Create Schedule", "When There Is No Solution", "Viewing Results", "Export CSV", "Language",
                "Error Messages", "Frequently Asked Questions"), english.stream().map(HelpContent.Topic::title).toList());
        assertEquals("Başlarken", turkish.get(0).title());
    }

    @Test
    void guideHasTheFileFormatsAndTheExampleLinesInBothLanguages() {
        for (List<HelpContent.Topic> guide : List.of(english, turkish)) {
            String all = text(guide);
            assertTrue(all.contains("M302;45"));
            assertTrue(all.contains("['20230602001', '20220601002', '20240201003']"));
            assertTrue(all.contains("START_DATE;2026-11-09"));
            assertTrue(all.contains("Course;Students;Date;Day;Start;End;Classrooms;Manual"));
        }
        // the example error messages are in the language of the guide, as on the screen
        assertTrue(text(english).contains("line 3: capacity must be a whole number"));
        assertTrue(text(turkish).contains("satır 3: kapasite bir tam sayı olmalı"));
    }

    @Test
    void exampleLinesAreKeptAsTheyAre() {
        HelpContent.Topic importing = english.get(1);
        HelpContent.Block example = importing.blocks().stream().filter(HelpContent.Block::code).findFirst().orElseThrow();
        assertEquals("ALL OF THE CLASSROOMS; AND THEIR CAPACITIES IN THE SYSTEM\nM302;45\nC104;120", example.text());
    }

    @Test
    void parserSplitsTopicsParagraphsAndExamples() {
        List<HelpContent.Topic> topics = HelpContent.parse("# One\nfirst line\nsame paragraph\n\n    code 1\n    code 2\nafter\n# Two\ntext\n");

        assertEquals(2, topics.size());
        assertEquals(List.of(
                new HelpContent.Block("first line\nsame paragraph", false),
                new HelpContent.Block("code 1\ncode 2", true),
                new HelpContent.Block("after", false)), topics.get(0).blocks());
        assertEquals("Two", topics.get(1).title());
    }

    private static String text(List<HelpContent.Topic> guide) {
        StringBuilder all = new StringBuilder();
        guide.forEach(t -> t.blocks().forEach(b -> all.append(b.text()).append("\n")));
        return all.toString();
    }
}
