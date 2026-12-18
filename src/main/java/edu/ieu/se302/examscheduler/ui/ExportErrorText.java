package edu.ieu.se302.examscheduler.ui;

import java.io.IOException;
import java.nio.file.FileSystemException;

/**
 * The message shown when Export CSV cannot write the file, in the language in use.
 * <p>
 * When the file is open in Excel, Windows does not let another program write it, and Java gives a
 * {@link FileSystemException} with a technical text from Windows (in the language of Windows).
 * A read-only file gives an {@link java.nio.file.AccessDeniedException}, which is also a
 * FileSystemException. In both cases the user sees what to do instead of the technical text.
 */
final class ExportErrorText {

    private ExportErrorText() {
    }

    static String of(IOException e, String fileName) {
        if (e instanceof FileSystemException) {
            return I18n.t("export.fileInUse", fileName);
        }
        return I18n.t("export.cannotWrite", fileName);
    }
}
