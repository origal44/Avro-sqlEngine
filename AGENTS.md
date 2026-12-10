# AGENTS.md

SQL engine that runs `SELECT` queries over Avro files. Java 21, Maven, JUnit 5.

## Commands

- Build and run all tests: `mvn test`
- One test class: `mvn test -Dtest=ParseSelectTest`
- Interactive CLI: run `com.avrosql.ParserDemo` (parser) or `com.avrosql.LexerDemo` (lexer only)

## Pipeline

SQL text → `Lexer` → tokens → `Parser` → `SelectStatement` (AST) → validator (planned) → executor (planned)

## Layout (`src/main/java/com/avrosql`)

- `lexer/`: `Lexer` drives the loop; each token kind has its own `TokenReader` in `lexer/reader/`
- `lexer/token/`: `Token` and `TokenType`
- `parser/`: `Parser` reads the clauses, `ExpressionParser` reads expressions (precedence climbing, see `Precedence`), `TokenCursor` moves over tokens, `Literals` converts literal tokens
- `parser/ast/`: immutable AST records implementing `Expr`, each with a source `Position`
- `exception/`: `QueryException` is the base for every error caused by the user's query; each one has an `ErrorCode`
- `cli/`: terminal menu, token and AST printers

Tests mirror this layout under `src/test/java`.

## Conventions

- Every user-facing error extends `QueryException` and has an `ErrorCode`. Tests assert on the code and position, not only on message text.
- Adding an `Expr` node: add the record in `parser/ast/`, then handle it in every `switch` over `Expr` (`AstPrinter` and others have no `default`, so the compiler shows what's missing).
- Keep comments few and short. Explain *why*, not *what*. No class-header paragraphs.
- Write the test first, then the code. A change is done only when `mvn test` passes.
- One concern per PR. Unrelated cleanup (renames, comment changes, formatting) goes in its own PR.

## Don't commit

- Generated output: `target/`, `graphify-out/`
- IDE files: `.idea/`, `*.iml`
