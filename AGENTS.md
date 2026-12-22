# AGENTS.md

Avro-sqlEngine is a small SQL engine, written from scratch in Java 21 (Maven, JUnit 5), that runs read-only `SELECT` queries over Avro files. There are no parser generators or SQL libraries: the lexer and the recursive-descent parser are hand-written.

Status: the lexer and parser are done and tested. The validator (checks names and types against the Avro schema) and the executor (reads the Avro file and produces rows) are planned and don't exist yet.

Supported SQL, one statement per query, ending with `;`:

```sql
SELECT [DISTINCT] * | expr [AS alias], ...
FROM table
[WHERE condition]
[GROUP BY expr, ...]
[HAVING condition]
[ORDER BY expr [ASC|DESC], ...]
[LIMIT n [OFFSET m]];
```

Expressions: column names, number / string / boolean / `NULL` literals, `+ - * / %`, comparisons (`= <> != < <= > >=`), `AND OR NOT`, `[NOT] BETWEEN`, `[NOT] IN (...)`, `[NOT] LIKE`, `IS [NOT] NULL`, and the aggregates `COUNT SUM AVG MIN MAX` (`COUNT(*)` too).

## Commands

- Build and run all tests: `mvn test`
- One test class: `mvn test -Dtest=ParseSelectTest`
- Interactive CLI: run `com.avrosql.ParserDemo` (parser) or `com.avrosql.LexerDemo` (lexer only)

## Pipeline

```
SQL text ──Lexer──▶ List<Token> ──Parser──▶ SelectStatement (AST) ──Validator──▶ ──Executor──▶ rows
                                                                    (planned)       (planned)
```

Each stage takes the previous stage's output and either returns its own result or throws a `QueryException`. A stage never sees raw text from earlier stages, only their output.

1. **Lexer** (`lexer/`): `new Lexer(sql).tokenize()` turns the text into tokens, always ending with `EOF`. It skips whitespace and knows only what a single token looks like; it doesn't check whether the tokens make sense together. Each token kind is read by its own `TokenReader` (`IdentifierReader`, `NumberReader`, `StringReader`, `OperatorReader`), and keywords are identifiers matched against `TokenType`. Every token keeps its line and column. Throws `LexicalException`, e.g. on `#` or an unclosed `'`.
2. **Parser** (`parser/`): `new Parser(tokens).parse()` returns one `SelectStatement`. `Parser` reads the clauses in the order shown above, and `ExpressionParser` reads expressions by precedence climbing: the levels in `Precedence` run weakest to tightest, so `a OR b AND c` parses as `a OR (b AND c)`. Number and string literals are converted by `Literals`. Throws `SyntaxException` with the token where parsing failed.
3. **AST** (`parser/ast/`): immutable records implementing the sealed `Expr` interface (`Literal`, `ColumnRef`, `Binary`, `Unary`, `Between`, `In`, `IsNull`, `Aggregate`), plus `SelectStatement`, `SelectItem` and `OrderItem`. Each `Expr` has a `Position` (where it starts in the query) so later stages can report errors at the right spot. Record constructors reject impossible values with `InvalidAstException`; that is a bug in our code, never a user error.
4. **Validator** (planned): will check the AST against the Avro schema (unknown columns, type mismatches, aggregates in `WHERE`) and throw a `QueryException` subclass with its own error codes.
5. **Executor** (planned): will read the Avro file and evaluate the validated AST into result rows.

## Layout (`src/main/java/com/avrosql`)

- `lexer/`: `Lexer` drives the loop, `Cursor` walks the characters, `Chars` classifies them
- `lexer/reader/`: one `TokenReader` per token kind; `TokenBuilder` collects a token's text
- `lexer/token/`: `Token` and `TokenType`
- `parser/`: `Parser`, `ExpressionParser`, `TokenCursor` (moves over tokens), `Literals`, `Precedence`
- `parser/ast/`: the AST records
- `exception/`: `QueryException` and `ErrorCode`
- `cli/`: terminal menu, token and AST printers

Tests mirror this layout under `src/test/java`. Helpers used only inside one package are package-private on purpose; only `Lexer`, `Parser` and the AST are public API.

## Errors

Every error caused by the user's query extends `QueryException` (unchecked). Its message is `"<problem> at line L, column C"`, and it carries:

- `code()`: an `ErrorCode` enum value (e.g. `UNEXPECTED_TOKEN`, `UNTERMINATED_STRING`) naming *what kind* of mistake it is. Codes are stable; message text is not, so it can be reworded freely.
- `line()` and `column()`: *where* the mistake is, 1-based, pointing at the first character of the bad token. The CLI uses the column to draw a `^` under it. Both are 0 when the position is unknown, and the message then leaves it out.
- `problem()`: the message without the position.

Tests check `code()`, `line()` and `column()`, never the message text. For example, `SELECT a FROM t\nWHERE ;` must fail with `EXPECTED_EXPRESSION` at line 2, column 7. A new kind of error gets a new `ErrorCode` and a row in `ErrorCodeTest`.

## Conventions

- **TDD.** Write a failing test first, then the code that makes it pass, then clean up. A change is done only when `mvn test` passes.
- Adding an `Expr` node: add the record in `parser/ast/`, then handle it in every `switch` over `Expr` (`AstPrinter` and others have no `default`, so the compiler shows what's missing).
- Keep comments few and short. Explain *why*, not *what*. No class-header paragraphs.
