package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.io.FileFormatException;
import edu.ieu.se302.examscheduler.service.ScheduleService.FileCheck;

import java.io.IOException;
import java.nio.file.NoSuchFileException;

/**
 * File error messages in the language in use (NFR-6, FR-16), for example
 * "classrooms.csv, line 3: capacity must be a whole number but found "12O"" in English and
 * "classrooms.csv, satır 3: kapasite bir tam sayı olmalı ama "12O" bulundu" in Turkish.
 * <p>
 * The readers give each problem a key (see {@link FileFormatException#getProblemKey()}); the text
 * is "fileError." + key in the language files. A problem without a key is shown in English.
 */
final class FileErrorText {

    private FileErrorText() {
    }

    /** The message for a wrong line in a file. */
    static String of(FileFormatException e) {
        if (e.getProblemKey() == null) {
            return e.getMessage();
        }
        String key = "fileError." + e.getProblemKey();
        String problem = I18n.t(key, e.getProblemValues().toArray());
        return I18n.t("fileError.line", e.getFileName(), e.getLineNumber(), problem);
    }

    /** The message for a file that could not be read at all (moved, renamed or locked). */
    static String of(IOException e, String fileName) {
        if (e instanceof NoSuchFileException) {
            return I18n.t("fileError.notFound", fileName);
        }
        return I18n.t("fileError.cannotRead", fileName);
    }

    /** The message for a file that was checked by the import (null if the file is fine). */
    static String of(FileCheck<?> check) {
        if (check.isOk()) {
            return null;
        }
        if (check.cause() instanceof FileFormatException e) {
            return of(e);
        }
        if (check.cause() instanceof IOException e && check.file() != null) {
            return of(e, check.file().getFileName().toString());
        }
        if (check.file() == null) {
            return I18n.t("fileError.noFile");
        }
        return check.error();
    }
}
