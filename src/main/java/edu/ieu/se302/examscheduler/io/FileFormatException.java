package edu.ieu.se302.examscheduler.io;

import java.util.List;

/**
 * Thrown when a line in an input file is not in the expected format.
 * The message tells the user the file name and the line number,
 * for example: "classrooms.csv, line 4: capacity must be a whole number".
 * <p>
 * The message is always in English. So that the screens can show the problem in the language in
 * use (NFR-6), the readers also give a key for the problem, for example "classroom.capacityNotNumber",
 * and the values in it, for example the wrong text "12O". The screens look the key up in their
 * language files as "fileError." + key.
 */
public class FileFormatException extends Exception {

    private final String fileName;
    private final int lineNumber;
    private final String problemKey;
    private final List<String> problemValues;

    /** A problem without a key; the screens show the English message. */
    public FileFormatException(String fileName, int lineNumber, String problem) {
        this(fileName, lineNumber, null, problem);
    }

    /**
     * @param problemKey    the key of the problem, for example "classroom.duplicate"
     * @param problem       the problem in English, for example "classroom \"M302\" is listed more than once"
     * @param problemValues the values in the problem, in order, for example "M302"
     */
    public FileFormatException(String fileName, int lineNumber, String problemKey, String problem,
                               String... problemValues) {
        super(fileName + ", line " + lineNumber + ": " + problem);
        this.fileName = fileName;
        this.lineNumber = lineNumber;
        this.problemKey = problemKey;
        this.problemValues = List.of(problemValues);
    }

    public String getFileName() {
        return fileName;
    }

    /** Line number in the file, starting from 1. */
    public int getLineNumber() {
        return lineNumber;
    }

    /** The key of the problem, or null if there is none. */
    public String getProblemKey() {
        return problemKey;
    }

    /** The values in the problem, in order (empty if there are none). */
    public List<String> getProblemValues() {
        return problemValues;
    }
}
