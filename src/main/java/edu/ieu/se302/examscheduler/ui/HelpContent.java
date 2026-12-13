package edu.ieu.se302.examscheduler.ui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The text of the user guide (NFR-1, NFR-6), read from help/user_guide_en.txt or
 * help/user_guide_tr.txt in src/main/resources.
 * <p>
 * A line starting with "# " starts a new topic. Empty lines separate paragraphs. Lines that start
 * with four spaces are examples (file lines, messages) and are shown in a fixed-width font.
 * The guide is inside the program, so it opens without the Internet and is part of the setup file.
 */
final class HelpContent {

    /** A paragraph of a topic; code is true for example lines. */
    record Block(String text, boolean code) {
    }

    record Topic(String title, List<Block> blocks) {
    }

    private HelpContent() {
    }

    /** The topics of the guide in the given language. */
    static List<Topic> load(Locale language) {
        String name = I18n.TURKISH.equals(language) ? "user_guide_tr.txt" : "user_guide_en.txt";
        try (InputStream in = HelpContent.class.getResourceAsStream("/edu/ieu/se302/examscheduler/help/" + name)) {
            if (in == null) {
                throw new IllegalStateException(name + " is missing");
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + name, e);
        }
    }

    static List<Topic> parse(String text) {
        List<Topic> topics = new ArrayList<>();
        String title = null;
        List<Block> blocks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        boolean code = false;

        for (String line : text.replace("\r", "").replace("﻿", "").split("\n", -1)) {
            boolean codeLine = line.startsWith("    ");
            if (line.startsWith("# ") || line.isBlank() || codeLine != code) {
                if (!paragraph.isEmpty()) {
                    blocks.add(new Block(paragraph.toString(), code));
                    paragraph.setLength(0);
                }
            }
            if (line.startsWith("# ")) {
                if (title != null) {
                    topics.add(new Topic(title, List.copyOf(blocks)));
                }
                title = line.substring(2).strip();
                blocks.clear();
                code = false;
                continue;
            }
            if (line.isBlank()) {
                continue;
            }
            code = codeLine;
            if (!paragraph.isEmpty()) {
                paragraph.append("\n");
            }
            paragraph.append(codeLine ? line.substring(4) : line.strip());
        }
        if (!paragraph.isEmpty()) {
            blocks.add(new Block(paragraph.toString(), code));
        }
        if (title != null) {
            topics.add(new Topic(title, List.copyOf(blocks)));
        }
        return topics;
    }
}
