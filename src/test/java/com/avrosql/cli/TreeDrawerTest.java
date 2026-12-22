package com.avrosql.cli;

import com.avrosql.lexer.Lexer;
import com.avrosql.parser.Parser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TreeDrawerTest {

    private static List<String> drawWhere(String condition) {
        return TreeDrawer.draw(new Parser(new Lexer("SELECT * FROM t WHERE " + condition + ";").tokenize())
                .parse().where().orElseThrow());
    }

    private static List<String> drawFirstItem(String item) {
        return TreeDrawer.draw(new Parser(new Lexer("SELECT " + item + " FROM t;").tokenize())
                .parse().items().get(0).expression());
    }

    @Test
    void leafIsJustItsLabel() {
        assertEquals(List.of("age"), drawWhere("age"));
        assertEquals(List.of("'TLV'"), drawWhere("'TLV'"));
    }

    @Test
    void parentIsCenteredOverTwoChildren() {
        assertEquals(List.of(
                "   >",
                "  / \\",
                "age  18"), drawWhere("age > 18"));
    }

    @Test
    void singleChildHangsStraightDown() {
        assertEquals(List.of(
                "NOT",
                " |",
                " >",
                "/ \\",
                "a  b"), drawWhere("NOT a > b"));
    }

    @Test
    void labelWiderThanChildrenPushesThemRight() {
        assertEquals(List.of(
                "IS NULL",
                "   |",
                "   x"), drawWhere("x IS NULL"));
    }

    @Test
    void withoutParenthesesAndIsUnderOr() {
        List<String> tree = drawWhere("a = 1 OR b = 2 AND c = 3");
        assertEquals("OR", tree.get(0).strip());
        assertEquals("AND", tree.get(2).strip().split("\\s+")[1]);
    }

    @Test
    void parenthesesPutOrUnderAnd() {
        List<String> tree = drawWhere("(a = 1 OR b = 2) AND c = 3");
        assertEquals("AND", tree.get(0).strip());
        assertEquals("OR", tree.get(2).strip().split("\\s+")[0]);
    }

    @Test
    void parenthesesDoNotAddANode() {
        assertEquals(drawWhere("a > 1"), drawWhere("((a > 1))"));
    }

    @Test
    void inHasOneEdgePerValue() {
        List<String> tree = drawWhere("x IN (1, 2, 3)");
        assertEquals("IN", tree.get(0).strip());
        assertEquals(4, tree.get(1).chars().filter(ch -> ch != ' ').count());
        assertEquals(List.of("x", "1", "2", "3"), List.of(tree.get(2).strip().split("\\s+")));
    }

    @Test
    void betweenHasValueLowAndHigh() {
        assertEquals(List.of(
                "BETWEEN",
                " / |\\",
                "x  1  3"), drawWhere("x BETWEEN 1 AND 3"));
    }

    @Test
    void unaryMinusUsesItsSymbol() {
        assertEquals(List.of("-", "|", "x"), drawWhere("-x"));
    }

    @Test
    void countStarIsALeafAndOtherAggregatesHaveAnArgument() {
        assertEquals(List.of("COUNT(*)"), drawFirstItem("COUNT(*)"));
        assertEquals(List.of(
                "SUM",
                " |",
                " x"), drawFirstItem("SUM(x)"));
    }

    @Test
    void noLineEndsWithSpaces() {
        for (String line : drawWhere("age BETWEEN 18 AND 30 AND city IN ('TLV', 'Haifa') OR NOT x IS NULL")) {
            assertEquals(line.stripTrailing(), line);
        }
    }

    @Test
    void doesNotAcceptNull() {
        assertThrows(NullPointerException.class, () -> TreeDrawer.draw(null));
    }
}
