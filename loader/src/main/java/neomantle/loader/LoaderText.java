package neomantle.loader;

import java.util.List;

/**
 * Text for ModLoadingIssue warnings. The whole English sentence goes in the translation key: FML has no translation
 * for it, so FMLTranslations.parseMessageWithFallback uses the key itself as the pattern, and the server log prints
 * the key as is. The pattern goes through MessageFormat on the client, where an ASCII apostrophe starts a quoted
 * section, braces are arguments and a percent sign followed by a letter is a format code, so those characters are
 * replaced in every dynamic part.
 */
final class LoaderText {
    private LoaderText() {
    }

    /** Makes text safe as a FML message pattern (apostrophe to a typographic one, braces to parentheses). */
    static String safe(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('\'', '\u2019').replace('{', '(').replace('}', ')').replace("%", " percent")
                .replace('\u2014', ',').replace('\u2013', ',').replace('\n', ' ').replace('\r', ' ').strip();
    }

    static String neoMantleMissing(Throwable t) {
        return safe("Neo Mantle could not be loaded from its jar: " + t.getClass().getSimpleName() + ": " + t.getMessage()
                + ". Download the jar again.");
    }

    static String configProblem(String problem) {
        return safe("config/" + LoaderConfig.FILE_NAME + " " + problem + ". Neo Mantle used its default settings.");
    }

    static String officialMantleFailed(String jar, List<String> users, Throwable t) {
        String who = users.isEmpty() ? "Mods that need it" : String.join(", ", users);
        return safe("Neo Mantle could not load Slime Knights' Mantle (" + jar + ") next to itself, so NeoForge keeps only Neo Mantle. "
                + who + " may crash without it. The log has the details (" + t.getClass().getSimpleName() + ").");
    }

    static String mantleDependentLeftOut(String name, String jar, Throwable t) {
        return safe(name + " (" + jar + ") was not loaded: Neo Mantle could not move it next to Slime Knights' Mantle, and next to "
                + "Neo Mantle it would crash. The log has the details (" + t.getClass().getSimpleName() + ").");
    }
}
