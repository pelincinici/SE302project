package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

/**
 * The language of the user interface (NFR-6): English or Turkish.
 * <p>
 * All texts on the screens come from the files i18n/messages.properties (English) and
 * i18n/messages_tr.properties (Turkish) in src/main/resources. A text is read with
 * {@code I18n.t("key")}; "{0}", "{1}" ... in a text are replaced with the given values.
 * <p>
 * The language is chosen from the Language menu. The choice is saved with Java Preferences,
 * so the program opens in the same language next time.
 */
public final class I18n {

    public static final Locale ENGLISH = Locale.ENGLISH;
    public static final Locale TURKISH = Locale.forLanguageTag("tr");
    public static final List<Locale> LANGUAGES = List.of(ENGLISH, TURKISH);

    private static final String BUNDLE = "edu.ieu.se302.examscheduler.i18n.messages";
    private static final String PREFERENCE = "language";

    private static Locale locale;
    private static ResourceBundle bundle;
    private static DateTimeFormatter dateFormat;
    private static DateTimeFormatter dayTitleFormat;
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    static {
        use(savedLanguage());
    }

    private I18n() {
    }

    /** The language in use now. */
    public static Locale getLocale() {
        return locale;
    }

    /** Uses a language without saving it (tests use this). */
    public static void use(Locale language) {
        locale = TURKISH.getLanguage().equals(language.getLanguage()) ? TURKISH : ENGLISH;
        // no fallback: the English texts must not be taken from the Turkish file on a Turkish computer
        bundle = ResourceBundle.getBundle(BUNDLE, locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        dateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy (EEEE)", locale);
        dayTitleFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale);
    }

    /** Uses a language and remembers it for the next start of the program. */
    public static void choose(Locale language) {
        use(language);
        try {
            Preferences.userNodeForPackage(I18n.class).put(PREFERENCE, locale.getLanguage());
        } catch (SecurityException | IllegalStateException e) {
            // the choice is still used now; it is only not remembered
        }
    }

    private static Locale savedLanguage() {
        try {
            return Locale.forLanguageTag(Preferences.userNodeForPackage(I18n.class).get(PREFERENCE, "en"));
        } catch (SecurityException | IllegalStateException e) {
            return ENGLISH;
        }
    }

    /**
     * The text with the given key in the language in use. "{0}", "{1}" ... are replaced with the
     * values. If a key is missing, the key itself is shown, so the program does not stop.
     */
    public static String t(String key, Object... values) {
        String text;
        try {
            text = bundle.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        for (int i = 0; i < values.length; i++) {
            text = text.replace("{" + i + "}", String.valueOf(values[i]));
        }
        return text;
    }

    /** One text for 1 and another for more, for example "1 exam" / "3 exams". Keys: key.one and key.many. */
    public static String count(String key, int n) {
        return t(n == 1 ? key + ".one" : key + ".many", n);
    }

    /** For example "9 November 2026 (Monday)" or "9 Kasım 2026 (Pazartesi)" (FR-17). */
    public static String date(LocalDate date) {
        return date.format(dateFormat);
    }

    /** For example "Monday, 9 November 2026", used in the Day View list. */
    public static String dayTitle(LocalDate date) {
        return date.format(dayTitleFormat);
    }

    /** For example "09.11.2026". */
    public static String shortDate(LocalDate date) {
        return date.format(SHORT_DATE);
    }

    /** For example "09:00–11:00". */
    public static String hours(TimeSlot slot) {
        return slot.getStart().format(TIME) + "–" + slot.getEnd().format(TIME);
    }

    /** For example "9 November 2026 (Monday), 09:00–11:00". */
    public static String dateAndHours(TimeSlot slot) {
        return date(slot.getDate()) + ", " + hours(slot);
    }

    /** For example "09.11.2026 – 13.11.2026, 4 slots a day". */
    public static String period(ExamPeriod period) {
        return t("period.short", shortDate(period.getStartDate()), shortDate(period.getEndDate()),
                period.getSlotsPerDay());
    }

    /** The name of a language in that language, for the Language menu. */
    public static String languageName(Locale language) {
        return TURKISH.equals(language) ? "Türkçe" : "English";
    }
}
