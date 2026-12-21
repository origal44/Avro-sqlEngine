package com.avrosql;

// Everything ParserDemo prints, in one place.
final class ParserDemoText {

    static final String BANNER = """
                _    __     __ ____    ___      ____    ___   _
               / \\   \\ \\   / /|  _ \\  / _ \\    / ___|  / _ \\ | |
              / _ \\   \\ \\ / / | |_) || | | |   \\___ \\ | | | || |
             / ___ \\   \\ V /  |  _ < | |_| |    ___) || |_| || |___
            /_/   \\_\\   \\_/   |_| \\_\\ \\___/    |____/  \\__\\_\\|_____|

                                  P A R S E R
            """;
    static final String INTRO = "Type a query on one line, ending with ';', and press Enter.";
    static final String EXIT_HINT = "Enter an empty line to exit.";
    static final String PROMPT = "sql> ";
    static final String INDENT = "  ";
    static final String WHERE_HEADING = "WHERE as a tree:";
    static final String ERROR_MARKER = "^";
    static final String ERROR_LABEL = "Error: ";
    static final String GOODBYE = "Goodbye.";

    private ParserDemoText() {
    }
}
