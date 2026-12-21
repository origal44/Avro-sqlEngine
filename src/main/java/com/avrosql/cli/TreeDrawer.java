package com.avrosql.cli;

import com.avrosql.lexer.token.TokenType;
import com.avrosql.parser.ast.Aggregate;
import com.avrosql.parser.ast.Between;
import com.avrosql.parser.ast.Binary;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.In;
import com.avrosql.parser.ast.IsNull;
import com.avrosql.parser.ast.Literal;
import com.avrosql.parser.ast.Unary;

import java.util.ArrayList;
import java.util.List;

// Draws an expression top-down: the root on the first line, each parent centered over its children.
public final class TreeDrawer {

    private static final int GAP = 2;

    private record Node(String label, List<Node> children) {
        Node(String label, Node... children) {
            this(label, List.of(children));
        }
    }

    // lines all have the same width; center is the column of the label's middle
    private record Block(List<String> lines, int width, int center) {
    }

    private TreeDrawer() {
    }

    public static List<String> draw(Expr expression) {
        List<String> lines = new ArrayList<>();
        for (String line : layout(toNode(expression)).lines()) {
            lines.add(line.stripTrailing());
        }
        return lines;
    }

    private static Block layout(Node node) {
        String label = node.label();
        if (node.children().isEmpty()) {
            return new Block(List.of(label), label.length(), label.length() / 2);
        }

        // children side by side
        List<Block> children = node.children().stream().map(TreeDrawer::layout).toList();
        List<Integer> starts = new ArrayList<>();
        int width = 0;
        for (Block child : children) {
            starts.add(width);
            width += child.width() + GAP;
        }
        width -= GAP;

        int firstCenter = starts.get(0) + children.get(0).center();
        int lastCenter = starts.get(children.size() - 1) + children.get(children.size() - 1).center();
        int center = (firstCenter + lastCenter) / 2;

        // a label wider than its children pushes them right
        int labelStart = center - label.length() / 2;
        int shift = Math.max(0, -labelStart);
        center += shift;
        labelStart += shift;
        width = Math.max(width + shift, labelStart + label.length());

        char[] labelRow = blank(width);
        label.getChars(0, label.length(), labelRow, labelStart);

        // each edge sits halfway between the parent and the child
        char[] edgeRow = blank(width);
        for (int i = 0; i < children.size(); i++) {
            int childCenter = shift + starts.get(i) + children.get(i).center();
            char edge = childCenter < center ? '/' : childCenter > center ? '\\' : '|';
            edgeRow[(center + childCenter) / 2] = edge;
        }

        List<String> lines = new ArrayList<>();
        lines.add(new String(labelRow));
        lines.add(new String(edgeRow));
        int height = children.stream().mapToInt(child -> child.lines().size()).max().orElse(0);
        for (int row = 0; row < height; row++) {
            char[] line = blank(width);
            for (int i = 0; i < children.size(); i++) {
                Block child = children.get(i);
                if (row < child.lines().size()) {
                    child.lines().get(row).getChars(0, child.width(), line, shift + starts.get(i));
                }
            }
            lines.add(new String(line));
        }
        return new Block(lines, width, center);
    }

    private static char[] blank(int width) {
        return " ".repeat(width).toCharArray();
    }

    // '>' rather than GREATER; keywords like AND have no symbol and keep their name
    private static String operator(TokenType op) {
        return op.symbols().isEmpty() ? op.name() : op.symbols().get(0);
    }

    // no default branch: a new Expr type must fail to compile here until it is handled
    private static Node toNode(Expr expression) {
        return switch (expression) {
            case ColumnRef c -> new Node(c.name());
            case Literal l -> new Node(literal(l.value()));
            case Binary b -> new Node(operator(b.op()), toNode(b.left()), toNode(b.right()));
            case Unary u -> new Node(operator(u.op()), toNode(u.operand()));
            case IsNull n -> new Node("IS NULL", toNode(n.operand()));
            case Between b -> new Node("BETWEEN", toNode(b.value()), toNode(b.low()), toNode(b.high()));
            case In in -> {
                List<Node> children = new ArrayList<>();
                children.add(toNode(in.value()));
                in.values().forEach(value -> children.add(toNode(value)));
                yield new Node("IN", children);
            }
            case Aggregate a -> a.argument()
                    .map(argument -> new Node(a.function().name(), toNode(argument)))
                    .orElseGet(() -> new Node(a.function() + "(*)"));
        };
    }

    private static String literal(Object value) {
        return value instanceof String text ? "'" + text + "'" : String.valueOf(value).toUpperCase();
    }
}
